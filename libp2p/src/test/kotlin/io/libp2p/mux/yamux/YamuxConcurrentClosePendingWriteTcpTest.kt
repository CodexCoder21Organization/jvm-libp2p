package io.libp2p.mux.yamux

import io.libp2p.core.P2PChannel
import io.libp2p.core.P2PChannelHandler
import io.libp2p.core.Stream
import io.libp2p.core.dsl.host
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.protocol.ProtocolMessageHandler
import io.libp2p.security.noise.NoiseXXSecureChannel
import io.libp2p.transport.implementation.ConnectionOverNetty
import io.libp2p.transport.implementation.StreamOverNetty
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.channels.ClosedChannelException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class YamuxConcurrentClosePendingWriteTcpTest {
    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2])
    fun `competing child and parent closes settle a credit blocked write once`(parentSide: Int) {
        val protocol = "/test/yamux-concurrent-close-pending-write/1.0.0"
        val received = LinkedBlockingQueue<StreamOverNetty>()
        val replies = LinkedBlockingQueue<Int>()
        val remoteOpens = AtomicInteger()
        val localClosed = AtomicInteger()
        val remoteClosed = AtomicInteger()
        val errors = ConcurrentLinkedQueue<Throwable>()
        val binding =
            object : StrictProtocolBinding<Stream>(
                protocol,
                object : P2PChannelHandler<Stream> {
                    override fun initChannel(ch: P2PChannel): CompletableFuture<Stream> {
                        val stream = ch as StreamOverNetty
                        stream.pushHandler(
                            object : ProtocolMessageHandler<ByteBuf> {
                                override fun onMessage(
                                    stream: Stream,
                                    msg: ByteBuf
                                ) {
                                    if (stream.isInitiator) replies.add(msg.readInt()) else stream.writeAndFlush(msg.retain())
                                }

                                override fun onClosed(stream: Stream) {
                                    (if (stream.isInitiator) localClosed else remoteClosed).incrementAndGet()
                                }

                                override fun onException(cause: Throwable?) {
                                    if (cause != null) errors.add(cause)
                                }
                            }
                        )
                        if (!stream.isInitiator) {
                            if (remoteOpens.incrementAndGet() == 1) stream.nettyChannel.config().isAutoRead = false
                            received.add(stream)
                        }
                        return CompletableFuture.completedFuture(stream)
                    }
                }
            ) {}
        val createHost = {
            host {
                transports { +::TcpTransport }
                secureChannels { add(::NoiseXXSecureChannel) }
                muxers { +StreamMuxerProtocol.getYamux() }
                network { listen("/ip4/127.0.0.1/tcp/0") }
                protocols { +binding }
            }
        }
        val server = createHost()
        val client = createHost()
        val callers = Executors.newFixedThreadPool(12)
        val start = CountDownLatch(1)
        val payload = Unpooled.buffer(INITIAL_WINDOW_SIZE + 1).writeZero(INITIAL_WINDOW_SIZE + 1)
        try {
            server.start().get(10, TimeUnit.SECONDS)
            client.start().get(10, TimeUnit.SECONDS)
            val outgoing =
                client.newStream<Stream>(listOf(protocol), server.peerId, server.listenAddresses().first())
                    .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            val incoming = received.poll(10, TimeUnit.SECONDS)!!
            val sibling =
                client.newStream<Stream>(listOf(protocol), outgoing.connection)
                    .controller.get(10, TimeUnit.SECONDS)
            val remoteSibling = received.poll(10, TimeUnit.SECONDS)!!
            sibling.writeAndFlushWithFuture(Unpooled.buffer(4).writeInt(41)).get(10, TimeUnit.SECONDS)
            assertEquals(41, replies.poll(10, TimeUnit.SECONDS))
            val write = outgoing.writeAndFlushWithFuture(payload.retain())
            outgoing.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            assertFalse(write.isDone, "The final byte must wait for peer receive credit before callers race")
            val completions = AtomicInteger()
            val reenteredClose =
                write.handle { _, _ ->
                    completions.incrementAndGet()
                    outgoing.close()
                }.thenCompose { it }
            val ready = CountDownLatch(12)
            val closes =
                (0 until 12).map { caller ->
                    callers.submit<Unit> {
                        ready.countDown()
                        check(start.await(10, TimeUnit.SECONDS)) { "Close callers were not released" }
                        when {
                            parentSide == 1 && caller % 3 == 2 -> incoming.connection.close()
                            parentSide == 2 && caller % 3 == 2 -> outgoing.connection.close()
                            caller % 2 == 0 -> outgoing.close()
                            else -> incoming.close()
                        }.get(10, TimeUnit.SECONDS)
                        Unit
                    }
                }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "Every genuine close caller must reach the start barrier")
            start.countDown()
            closes.forEach { it.get(10, TimeUnit.SECONDS) }
            val failure = assertThrows(ExecutionException::class.java) { write.get(10, TimeUnit.SECONDS) }.cause
            assertInstanceOf(ClosedChannelException::class.java, failure)
            assertEquals(null, failure!!.message)
            reenteredClose.get(10, TimeUnit.SECONDS)
            listOf(outgoing, incoming).forEach { it.closeFuture().get(10, TimeUnit.SECONDS) }
            listOf(outgoing, incoming).forEach { it.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS) }
            assertEquals(1, completions.get(), "The accepted write callback must run exactly once")
            assertEquals(1, payload.refCnt(), "Competing closes must release exactly the write-owned reference")
            assertTrue(payload.release(), "The caller's final reference must deallocate the buffer")
            assertEquals(0, payload.refCnt())
            if (parentSide == 0) {
                assertFalse(outgoing.connection.closeFuture().isDone)
                assertFalse(incoming.connection.closeFuture().isDone)
                assertEquals(1, localClosed.get(), "Only the target child closes locally")
                assertEquals(1, remoteClosed.get(), "Only the target child closes remotely")
                sibling.writeAndFlushWithFuture(Unpooled.buffer(4).writeInt(42)).get(10, TimeUnit.SECONDS)
                assertEquals(42, replies.poll(10, TimeUnit.SECONDS), "The existing sibling must still carry traffic")
                assertFalse(sibling.closeFuture().isDone)
                assertFalse(remoteSibling.closeFuture().isDone)
            } else {
                listOf(outgoing.connection, incoming.connection, sibling, remoteSibling).forEach {
                    it.closeFuture().get(10, TimeUnit.SECONDS)
                }
                listOf(outgoing.connection, incoming.connection).forEach {
                    (it as ConnectionOverNetty).nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
                }
                assertEquals(2, localClosed.get(), "Each child must report local closure once")
                assertEquals(2, remoteClosed.get(), "Each child must report remote closure once")
            }
            assertEquals(emptyList<Throwable>(), errors.toList(), "No duplicate release or protocol callback error is allowed")
        } finally {
            start.countDown()
            callers.shutdownNow()
            try {
                assertTrue(callers.awaitTermination(10, TimeUnit.SECONDS))
            } finally {
                try {
                    client.stop().get(10, TimeUnit.SECONDS)
                } finally {
                    try {
                        server.stop().get(10, TimeUnit.SECONDS)
                    } finally {
                        if (payload.refCnt() > 0) payload.release()
                    }
                }
            }
        }
    }
}
