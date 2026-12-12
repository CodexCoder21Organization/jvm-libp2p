package io.libp2p.mux.yamux

import io.libp2p.core.ConnectionHandler
import io.libp2p.core.P2PChannel
import io.libp2p.core.P2PChannelHandler
import io.libp2p.core.Stream
import io.libp2p.core.dsl.host
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.protocol.ProtocolMessageHandler
import io.libp2p.security.plaintext.PlaintextInsecureChannel
import io.libp2p.transport.implementation.ConnectionOverNetty
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelOption
import io.netty.handler.codec.FixedLengthFrameDecoder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.RepeatedTest
import java.lang.management.ManagementFactory
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class YamuxOrderlyStreamCloseTest {
    @RepeatedTest(10)
    fun `one shot replies close cleanly and leave their parent reusable`() {
        exerciseOneShotCloses(1_000)
    }

    private fun exerciseOneShotCloses(iterations: Int): Long {
        val protocol = "/test/yamux-one-shot-close/1.0.0"
        val failures = ConcurrentLinkedQueue<Throwable>()
        val peers = ConcurrentLinkedQueue<Endpoint>()
        val binding = object : StrictProtocolBinding<Endpoint>(
            protocol,
            object : P2PChannelHandler<Endpoint> {
                override fun initChannel(ch: P2PChannel): CompletableFuture<Endpoint> {
                    val stream = ch as Stream
                    val endpoint = Endpoint(stream)
                    stream.pushHandler(FixedLengthFrameDecoder(4))
                    stream.pushHandler(object : ProtocolMessageHandler<ByteBuf> {
                        override fun onMessage(stream: Stream, msg: ByteBuf) {
                            if (stream.isInitiator) {
                                endpoint.reply.complete(msg.readInt())
                            } else {
                                stream.writeAndFlushWithFuture(msg.retain()).whenComplete { _, failure ->
                                    if (failure != null) failures.add(failure)
                                    stream.close().whenComplete { _, closeFailure ->
                                        if (closeFailure != null) failures.add(closeFailure)
                                    }
                                }
                            }
                        }

                        override fun onClosed(stream: Stream) {
                            endpoint.closed.complete(Unit)
                        }

                        override fun onException(cause: Throwable?) {
                            failures.add(checkNotNull(cause))
                        }
                    })
                    if (!stream.isInitiator) peers.add(endpoint)
                    return CompletableFuture.completedFuture(endpoint)
                }
            }
        ) {}
        val createHost = {
            host {
                transports { +::TcpTransport }
                // Use a real plaintext binding to focus this workload on Yamux stream handling.
                secureChannels { add(::PlaintextInsecureChannel) }
                muxers { +StreamMuxerProtocol.getYamux() }
                network { listen("/ip4/127.0.0.1/tcp/0") }
                protocols { +binding }
            }
        }
        val servers = List(4) { createHost() }
        val client = createHost()
        for (node in servers + client) {
            node.addConnectionHandler(
                ConnectionHandler { connection ->
                    // Keep tiny request/reply frames independent of TCP coalescing timers.
                    (connection as ConnectionOverNetty).nettyChannel.config().setOption(ChannelOption.TCP_NODELAY, true)
                }
            )
        }
        // Leave half of the default ACK backlog for peer/control stream setup.
        val concurrency = DEFAULT_ACK_BACKLOG_LIMIT / 2
        val workers = Executors.newFixedThreadPool(concurrency)
        try {
            CompletableFuture.allOf(*(servers + client).map { it.start() }.toTypedArray())
                .get(10, TimeUnit.SECONDS)
            val parents = servers.map { server ->
                client.network.connect(server.peerId, server.listenAddresses().first()).get(10, TimeUnit.SECONDS)
            }
            val cpu = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
            val before = cpu.processCpuTime
            val jobs = (0 until concurrency).map { worker ->
                workers.submit {
                    val parent = parents[worker % parents.size]
                    // Each worker reuses its child slot only after both close callbacks finish.
                    for (index in worker until iterations step concurrency) {
                        val endpoint = client.newStream<Endpoint>(listOf(protocol), parent)
                            .controller.get(10, TimeUnit.SECONDS)
                        endpoint.stream.writeAndFlushWithFuture(Unpooled.buffer(4).writeInt(index))
                            .get(10, TimeUnit.SECONDS)
                        assertEquals(index, endpoint.reply.get(10, TimeUnit.SECONDS))
                        endpoint.closed.get(10, TimeUnit.SECONDS)
                        endpoint.stream.closeFuture().get(10, TimeUnit.SECONDS)
                        endpoint.stream.close().get(10, TimeUnit.SECONDS)
                    }
                }
            }
            jobs.forEach { it.get(60, TimeUnit.SECONDS) }
            assertEquals(iterations, peers.size)
            peers.forEach {
                it.closed.get(10, TimeUnit.SECONDS)
                it.stream.closeFuture().get(10, TimeUnit.SECONDS)
            }
            val elapsed = cpu.processCpuTime - before
            parents.forEach { parent ->
                assertFalse(parent.closeFuture().isDone, "Child closure must preserve the shared connection")
            }
            assertTrue(failures.isEmpty(), "Routine closes must not surface errors: $failures")
            return elapsed
        } finally {
            workers.shutdownNow()
            try {
                assertTrue(workers.awaitTermination(10, TimeUnit.SECONDS))
            } finally {
                try {
                    client.stop().get(10, TimeUnit.SECONDS)
                } finally {
                    CompletableFuture.allOf(*servers.map { it.stop() }.toTypedArray()).get(10, TimeUnit.SECONDS)
                }
            }
        }
    }

    private class Endpoint(val stream: Stream) {
        val reply = CompletableFuture<Int>()
        val closed = CompletableFuture<Unit>()
    }

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            val workload = YamuxOrderlyStreamCloseTest()
            workload.exerciseOneShotCloses(2_000)
            repeat(5) { sample ->
                val cpuNanos = workload.exerciseOneShotCloses(20_000)
                println("ONE_SHOT_CPU sample=$sample streams=20000 cpuSeconds=${cpuNanos / 1_000_000_000.0}")
            }
        }
    }
}
