package io.libp2p.core

import io.libp2p.core.dsl.HostBuilder
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.etc.util.netty.mux.RemoteWriteClosed
import io.libp2p.mux.yamux.INITIAL_WINDOW_SIZE
import io.libp2p.protocol.Ping
import io.libp2p.protocol.PingBinding
import io.libp2p.protocol.PingProtocol
import io.libp2p.security.tls.TlsSecureChannel
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class PingResponderWindowCloseTest {
    @Test
    fun `Ping responder drains an above window echo after EOF while its peer is paused`() {
        val peerReady = CompletableFuture<ChannelHandlerContext>()
        val peerEOF = CompletableFuture<ByteArray>()
        val responderReady = CompletableFuture<Stream>()
        val responderEOFHandled = CompletableFuture<ChannelHandlerContext>()
        val received = ByteArrayOutputStream()
        val peerBinding = object : StrictProtocolBinding<Stream>(
            "/ipfs/ping/1.0.0",
            object : P2PChannelHandler<Stream> {
                override fun initChannel(ch: P2PChannel): CompletableFuture<Stream> {
                    val stream = ch as Stream
                    stream.pushHandler(object : ChannelInboundHandlerAdapter() {
                        override fun handlerAdded(ctx: ChannelHandlerContext) {
                            ctx.channel().config().isAutoRead = false
                            peerReady.complete(ctx)
                        }
                        override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
                            val data = msg as ByteBuf
                            try {
                                val bytes = ByteArray(data.readableBytes())
                                data.readBytes(bytes)
                                received.write(bytes)
                            } finally {
                                data.release()
                            }
                        }
                        override fun userEventTriggered(ctx: ChannelHandlerContext, evt: Any) {
                            if (evt == RemoteWriteClosed) peerEOF.complete(received.toByteArray())
                            ctx.fireUserEventTriggered(evt)
                        }
                    })
                    return CompletableFuture.completedFuture(stream)
                }
            }
        ) {}
        val responderProtocol = object : PingProtocol() {
            override fun initProtocolStream(stream: Stream) {
                responderReady.complete(stream)
                stream.pushHandler(object : ChannelInboundHandlerAdapter() {
                    override fun userEventTriggered(ctx: ChannelHandlerContext, evt: Any) {
                        ctx.fireUserEventTriggered(evt)
                        if (evt == RemoteWriteClosed) responderEOFHandled.complete(ctx)
                    }
                })
                super.initProtocolStream(stream)
            }
        }
        val client = HostBuilder()
            .transport(::TcpTransport)
            .secureChannel(TlsSecureChannel::ECDSA)
            .muxer(StreamMuxerProtocol::getYamux)
            .build()
        val server = HostBuilder()
            .transport(::TcpTransport)
            .secureChannel(TlsSecureChannel::ECDSA)
            .muxer(StreamMuxerProtocol::getYamux)
            .protocol(PingBinding(responderProtocol))
            .listen("/ip4/127.0.0.1/tcp/0")
            .build()
        try {
            client.start().get(5, TimeUnit.SECONDS)
            server.start().get(5, TimeUnit.SECONDS)
            val connection = client.network.connect(server.peerId, server.listenAddresses().single())
                .get(5, TimeUnit.SECONDS)
            val stream = connection.muxerSession().createStream(peerBinding).controller.get(5, TimeUnit.SECONDS)
            val context = peerReady.get(5, TimeUnit.SECONDS)
            val responder = responderReady.get(5, TimeUnit.SECONDS)
            val sibling = connection.muxerSession().createStream(Ping()).controller.get(5, TimeUnit.SECONDS)
            assertThat(sibling.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
            val payload = ByteArray(3 * INITIAL_WINDOW_SIZE + 37) { (it % 251).toByte() }
            stream.writeAndFlushWithFuture(Unpooled.wrappedBuffer(payload)).get(5, TimeUnit.SECONDS)
            stream.closeWrite().get(5, TimeUnit.SECONDS)
            val responderContext = responderEOFHandled.get(5, TimeUnit.SECONDS)
            // Both callbacks and a later event-loop task must finish while the echo needs credit.
            responderContext.executor().submit {}.get(5, TimeUnit.SECONDS)
            context.executor().submit {
                assertThat(context.channel().config().isAutoRead).isFalse()
                assertThat(received.size()).isZero()
                assertThat(peerEOF.isDone).isFalse()
            }.get(5, TimeUnit.SECONDS)
            assertThat(sibling.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
            assertThat(stream.closeFuture().isDone).isFalse()
            assertThat(responder.closeFuture().isDone).isFalse()
            context.executor().submit { context.channel().config().isAutoRead = true }.get(5, TimeUnit.SECONDS)
            assertThatCode {
                assertThat(peerEOF.get(5, TimeUnit.SECONDS)).containsExactly(*payload)
            }.doesNotThrowAnyException()
            stream.closeFuture().get(5, TimeUnit.SECONDS)
            responder.closeFuture().get(5, TimeUnit.SECONDS)
            assertThat(sibling.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
            val laterSibling = connection.muxerSession().createStream(Ping()).controller.get(5, TimeUnit.SECONDS)
            assertThat(laterSibling.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
            assertThat(connection.closeFuture().isDone).isFalse()
        } finally {
            try {
                client.stop().get(5, TimeUnit.SECONDS)
            } finally {
                server.stop().get(5, TimeUnit.SECONDS)
            }
        }
    }
}
