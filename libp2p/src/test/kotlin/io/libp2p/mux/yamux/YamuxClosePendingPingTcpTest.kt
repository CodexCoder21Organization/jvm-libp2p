package io.libp2p.mux.yamux

import io.libp2p.core.ConnectionClosedException
import io.libp2p.core.Stream
import io.libp2p.core.dsl.host
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.protocol.PingBinding
import io.libp2p.protocol.PingController
import io.libp2p.protocol.PingProtocol
import io.libp2p.protocol.ProtocolMessageHandler
import io.libp2p.security.noise.NoiseXXSecureChannel
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class YamuxClosePendingPingTcpTest {
    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `local and remote child closes preserve pending call failure`(local: Boolean) {
        val requestReceived = CompletableFuture<Stream>()
        val binding =
            PingBinding(
                object : PingProtocol() {
                    override fun onStartResponder(stream: Stream): CompletableFuture<PingController> {
                        stream.pushHandler(
                            object : ProtocolMessageHandler<ByteBuf> {
                                override fun onMessage(
                                    stream: Stream,
                                    msg: ByteBuf
                                ) {
                                    // Receipt proves the call is in flight before either endpoint closes.
                                    requestReceived.complete(stream)
                                }
                            }
                        )
                        return CompletableFuture.completedFuture(PingResponder())
                    }
                }
            )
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
            val opened =
                client.newStream<PingController>(
                    listOf("/ipfs/ping/1.0.0"),
                    server.peerId,
                    server.listenAddresses().first()
                )
            val controller = opened.controller.get(10, TimeUnit.SECONDS)
            val outgoing = opened.stream.get(10, TimeUnit.SECONDS)
            val call = controller.ping()
            val incoming = requestReceived.get(10, TimeUnit.SECONDS)
            assertFalse(call.isDone)
            (if (local) outgoing else incoming).close().get(10, TimeUnit.SECONDS)
            val failure = assertThrows(ExecutionException::class.java) { call.get(10, TimeUnit.SECONDS) }.cause
            assertInstanceOf(ConnectionClosedException::class.java, failure)
            assertEquals("Connection is closed", failure!!.message)
            assertTrue(failure.stackTrace.isNotEmpty(), "A failed pending Ping must retain stack diagnostics")
            val closedCall = assertThrows(ExecutionException::class.java) { controller.ping().get(10, TimeUnit.SECONDS) }.cause
            assertInstanceOf(ConnectionClosedException::class.java, closedCall)
            assertEquals("Connection is closed", closedCall!!.message)
            assertTrue(closedCall.stackTrace.isNotEmpty(), "A failed closed-controller call must retain stack diagnostics")
            outgoing.closeFuture().get(10, TimeUnit.SECONDS)
            incoming.closeFuture().get(10, TimeUnit.SECONDS)
            assertFalse(outgoing.connection.closeFuture().isDone)
        } finally {
            try {
                client.stop().get(10, TimeUnit.SECONDS)
            } finally {
                server.stop().get(10, TimeUnit.SECONDS)
            }
        }
    }
}
