import com.sun.management.OperatingSystemMXBean
import com.sun.management.ThreadMXBean
import io.libp2p.core.P2PChannel
import io.libp2p.core.P2PChannelHandler
import io.libp2p.core.Stream
import io.libp2p.core.crypto.KeyType
import io.libp2p.core.crypto.generateKeyPair
import io.libp2p.core.dsl.host
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.security.noise.NoiseXXSecureChannel
import io.libp2p.security.plaintext.PlaintextInsecureChannel
import io.libp2p.transport.implementation.ConnectionOverNetty
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelDuplexHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelPromise
import io.netty.channel.SimpleChannelInboundHandler
import jdk.jfr.Configuration
import jdk.jfr.Recording
import java.nio.file.Path
import java.lang.management.ManagementFactory
import java.util.Locale
import java.util.Arrays
import kotlin.math.min
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Measurement only: the exact received bytes are checked, with no throughput cutoff. */
object TransportMeasurement {
    data class Controller(val stream: Stream, val ack: CompletableFuture<Unit>)

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.firstOrNull() ?: "noise"
        val recording = if (args.size > 1) Recording(Configuration.getConfiguration("profile")) else null
        val id = "/measurement/noise-throughput/1.0.0"
        val bytes = 64L * 1024 * 1024
        val payload = ByteArray(128 * 1024) { (it * 31 + 7).toByte() }
        val cipherFrames = AtomicLong()
        val cipherBytes = AtomicLong()
        val smallFrames = AtomicLong()
        val deliveryFrames = AtomicLong()
        val encryptedSizes = ConcurrentHashMap<Int, AtomicLong>()
        val encodedSizes = ConcurrentHashMap<String, AtomicLong>()
        fun snapshot(map: Map<String, AtomicLong>) = map.mapValues { it.value.get() }
        fun delta(map: Map<String, AtomicLong>, before: Map<String, Long>) =
            map.mapValues { (k, v) -> v.get() - (before[k] ?: 0L) }.filterValues { it != 0L }.toSortedMap()
        val binding = object : StrictProtocolBinding<Controller>(
            id,
            object : P2PChannelHandler<Controller> {
                override fun initChannel(ch: P2PChannel): CompletableFuture<Controller> {
                    val stream = ch as Stream
                    val ack = CompletableFuture<Unit>()
                    stream.pushHandler(object : SimpleChannelInboundHandler<ByteBuf>() {
                        private var received = 0L
                        private val scratch = ByteArray(payload.size)
                        override fun channelRead0(ctx: ChannelHandlerContext, msg: ByteBuf) {
                            try {
                                if (stream.isInitiator) {
                                    check(msg.readableBytes() == 1 && msg.readByte().toInt() == 1)
                                    ack.complete(Unit)
                                } else {
                                    deliveryFrames.incrementAndGet()
                                    while (msg.isReadable) {
                                        val offset = (received % payload.size).toInt()
                                        val count = min(msg.readableBytes(), payload.size - offset)
                                        msg.readBytes(scratch, 0, count)
                                        check(Arrays.equals(payload, offset, offset + count, scratch, 0, count)) { "Wrong bytes at $received" }
                                        received += count
                                    }
                                    check(received <= bytes)
                                    if (received == bytes) stream.writeAndFlushWithFuture(Unpooled.wrappedBuffer(byteArrayOf(1)))
                                }
                            } catch (failure: Throwable) {
                                ack.completeExceptionally(failure)
                                ctx.fireExceptionCaught(failure)
                                ctx.close()
                            }
                        }
                        @Deprecated("Deprecated in Java")
                        override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
                            ack.completeExceptionally(cause)
                            ctx.close()
                        }
                    })
                    return CompletableFuture.completedFuture(Controller(stream, ack))
                }
            }
        ) {}
        val create = {
            host {
                identity { factory = { generateKeyPair(KeyType.ED25519).first } }
                transports { +::TcpTransport }
                secureChannels {
                    if (mode == "plain") add(::PlaintextInsecureChannel) else add(::NoiseXXSecureChannel)
                }
                muxers { +StreamMuxerProtocol.getYamux() }
                network { listen("/ip4/127.0.0.1/tcp/0") }
                protocols { +binding }
            }
        }
        val server = create()
        val client = create()
        if (mode != "plain") {
            for (node in listOf(server, client)) node.addConnectionHandler { connection ->
                val channel = (connection as ConnectionOverNetty).nettyChannel
                channel.pipeline().addBefore("NoiseXXCodec", "count-cipher-frames", object : ChannelDuplexHandler() {
                    override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                        if (msg is ByteBuf) {
                            encryptedSizes.computeIfAbsent(msg.readableBytes()) { AtomicLong() }.incrementAndGet()
                            cipherFrames.incrementAndGet()
                            cipherBytes.addAndGet(msg.readableBytes().toLong())
                            if (msg.readableBytes() < 256) smallFrames.incrementAndGet()
                        }
                        ctx.write(msg, promise)
                    }
                })
                channel.pipeline().addAfter("NoisePacketSplitter", "count-yamux-buffer", object : ChannelDuplexHandler() {
                    override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                        if (msg is ByteBuf) encodedSizes.computeIfAbsent("${msg.readableBytes()}/${msg.capacity()}") { AtomicLong() }.incrementAndGet()
                        ctx.write(msg, promise)
                    }
                })
            }
        }
        val os = ManagementFactory.getOperatingSystemMXBean() as OperatingSystemMXBean
        val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean
        fun allocated() = threads.getThreadAllocatedBytes(threads.allThreadIds).filter { it >= 0 }.sum()
        var failure: Throwable? = null
        try {
            server.start().get(30, TimeUnit.SECONDS)
            client.start().get(30, TimeUnit.SECONDS)
            println("RUNTIME,${System.getProperty("java.runtime.version")},mode=$mode")
            // Five full warm transfers precede the measured samples; each stream has one final acknowledgement.
            for (round in -5 until 5) {
                val controller = client.newStream<Controller>(listOf(id), server.peerId, server.listenAddresses().first())
                    .controller.get(30, TimeUnit.SECONDS)
                val encryptedBefore = snapshot(encryptedSizes.mapKeys { it.key.toString() })
                val encodedBefore = snapshot(encodedSizes)
                val framesBefore = cipherFrames.get()
                val bytesBefore = cipherBytes.get()
                val smallBefore = smallFrames.get()
                val deliveriesBefore = deliveryFrames.get()
                if (round == 0) recording?.start()
                val allocBefore = allocated()
                val cpuBefore = os.processCpuTime
                val start = System.nanoTime()
                repeat(512) {
                    controller.stream.writeAndFlushWithFuture(Unpooled.wrappedBuffer(payload)).get(30, TimeUnit.SECONDS)
                }
                controller.ack.get(30, TimeUnit.SECONDS)
                val elapsed = System.nanoTime() - start
                val cpu = os.processCpuTime - cpuBefore
                val allocation = allocated() - allocBefore
                if (round >= 0) System.out.printf(Locale.ROOT,
                    "HOST,%d,%s,bytes=%d,MBps=%.3f,MiBps=%.3f,cpu_ms_per_MB=%.3f,alloc_bytes_per_MB=%.0f,wall_ms=%.3f,cipher_frames=%d,cipher_bytes=%d,small_cipher_frames=%d,delivery_frames=%d%n",
                    round, mode, bytes, bytes.toDouble() / elapsed * 1000,
                    bytes.toDouble() / (1024 * 1024) * 1e9 / elapsed, cpu.toDouble() / bytes,
                    allocation.toDouble() / (bytes / 1e6), elapsed / 1e6,
                    cipherFrames.get() - framesBefore, cipherBytes.get() - bytesBefore,
                    smallFrames.get() - smallBefore, deliveryFrames.get() - deliveriesBefore)
                if (round >= 0) println("FRAME_SIZES,$round,encrypted=" + delta(encryptedSizes.mapKeys { it.key.toString() }, encryptedBefore) +
                    ",yamux_readable_capacity=" + delta(encodedSizes, encodedBefore))
                controller.stream.close().get(30, TimeUnit.SECONDS)
            }
        } catch (cause: Throwable) {
            failure = cause
        } finally {
            if (recording != null) try {
                recording.stop()
                recording.dump(Path.of(args[1]))
            } catch (cause: Throwable) {
                if (failure == null) failure = cause else failure.addSuppressed(cause)
            } finally {
                recording.close()
            }
            for (node in listOf(client, server)) try {
                node.stop().get(30, TimeUnit.SECONDS)
            } catch (cause: Throwable) {
                if (failure == null) failure = cause else failure.addSuppressed(cause)
            }
        }
        failure?.let { throw it }
    }
}
