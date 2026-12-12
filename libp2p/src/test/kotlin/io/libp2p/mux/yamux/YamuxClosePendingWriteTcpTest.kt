package io.libp2p.mux.yamux

import io.libp2p.core.ConnectionClosedException
import io.libp2p.core.P2PChannel
import io.libp2p.core.P2PChannelHandler
import io.libp2p.core.Stream
import io.libp2p.core.dsl.host
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.security.noise.NoiseXXSecureChannel
import io.libp2p.transport.implementation.StreamOverNetty
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.Unpooled
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class YamuxClosePendingWriteTcpTest {
    @ParameterizedTest
    @ValueSource(ints = [0, 1, 2])
    fun `closing while a write waits for receive credit keeps its failure`(closeSide: Int) {
        val protocol = "/test/yamux-close-pending-write/1.0.0"
        val received = CompletableFuture<Stream>()
        val binding = object : StrictProtocolBinding<Stream>(
            protocol,
            object : P2PChannelHandler<Stream> {
                override fun initChannel(ch: P2PChannel): CompletableFuture<Stream> {
                    val stream = ch as StreamOverNetty
                    if (!stream.isInitiator) {
                        // Withhold receive credit through the public Netty stream adapter.
                        stream.nettyChannel.config().isAutoRead = false
                        received.complete(stream)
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
        try {
            server.start().get(10, TimeUnit.SECONDS)
            client.start().get(10, TimeUnit.SECONDS)
            val outgoing = client.newStream<Stream>(listOf(protocol), server.peerId, server.listenAddresses().first())
                .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            val incoming = received.get(10, TimeUnit.SECONDS)
            val payload = Unpooled.buffer(INITIAL_WINDOW_SIZE + 1).writeZero(INITIAL_WINDOW_SIZE + 1)
            val write = outgoing.writeAndFlushWithFuture(payload)
            outgoing.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            assertFalse(write.isDone, "The final byte must wait for peer receive credit")
            val reenteredClose = CompletableFuture<Unit>()
            write.whenComplete { _, _ ->
                outgoing.close().whenComplete { _, failure ->
                    if (failure == null) reenteredClose.complete(Unit) else reenteredClose.completeExceptionally(failure)
                }
            }
            when (closeSide) {
                0 -> outgoing.close().get(10, TimeUnit.SECONDS)
                1 -> incoming.close().get(10, TimeUnit.SECONDS)
                else -> incoming.connection.close().get(10, TimeUnit.SECONDS)
            }
            val failure = assertThrows(ExecutionException::class.java) { write.get(10, TimeUnit.SECONDS) }.cause
            assertInstanceOf(ConnectionClosedException::class.java, failure)
            val streamId = outgoing.nettyChannel.id().asLongText()
            val expected = if (closeSide == 0) {
                "Yamux stream was reset with buffered data: $streamId"
            } else {
                "Yamux connection closed with buffered data: $streamId"
            }
            assertEquals(expected, failure!!.message)
            reenteredClose.get(10, TimeUnit.SECONDS)
            outgoing.closeFuture().get(10, TimeUnit.SECONDS)
            incoming.closeFuture().get(10, TimeUnit.SECONDS)
            assertEquals(0, payload.refCnt(), "A closed stream must release its accepted payload")
            if (closeSide != 2) {
                assertFalse(outgoing.connection.closeFuture().isDone, "Child close must leave its parent usable")
                val sibling = client.newStream<Stream>(listOf(protocol), outgoing.connection)
                    .controller.get(10, TimeUnit.SECONDS)
                sibling.close().get(10, TimeUnit.SECONDS)
            }
        } finally {
            try {
                client.stop().get(10, TimeUnit.SECONDS)
            } finally {
                server.stop().get(10, TimeUnit.SECONDS)
            }
        }
    }
}
