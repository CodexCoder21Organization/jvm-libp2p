package io.libp2p.core

import io.libp2p.core.dsl.HostBuilder
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.mux.yamux.YamuxFrame
import io.libp2p.protocol.Ping
import io.libp2p.security.tls.TlsSecureChannel
import io.libp2p.transport.tcp.TcpTransport
import io.netty.channel.ChannelDuplexHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelPromise
import io.netty.util.concurrent.Future
import io.netty.util.concurrent.PromiseCombiner
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.jupiter.api.RepeatedTest
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class LargeTlsPingFragmentationTest {
    @RepeatedTest(10)
    fun `split requests preserve ping replies without a pending write gate`() {
        val size = 200 * 1024
        val fragmentedRequests = AtomicInteger()
        val client = HostBuilder()
            .transport(::TcpTransport)
            .secureChannel(TlsSecureChannel::ECDSA)
            .muxer(StreamMuxerProtocol::getYamux)
            .builderModifier { builder ->
                builder.debug.muxFramesHandler.addHandler { connection ->
                    connection.pushHandler(object : ChannelDuplexHandler() {
                        override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                            val data = (msg as? YamuxFrame)?.data
                            if (msg is YamuxFrame && data?.readableBytes() == size && fragmentedRequests.compareAndSet(0, 1)) {
                                val first = YamuxFrame(msg.id, msg.type, msg.flags, (size / 2).toLong(), data.retainedSlice(data.readerIndex(), size / 2))
                                val second = YamuxFrame(msg.id, msg.type, emptySet(), (size / 2).toLong(), data.retainedSlice(data.readerIndex() + size / 2, size / 2))
                                msg.release()
                                val completion = PromiseCombiner(ctx.executor())
                                listOf<Future<*>>(ctx.write(first), ctx.write(second)).forEach { completion.add(it) }
                                completion.finish(promise)
                            } else {
                                ctx.write(msg, promise)
                            }
                        }
                    })
                }
            }
            .build()
        val server = HostBuilder()
            .transport(::TcpTransport)
            .secureChannel(TlsSecureChannel::ECDSA)
            .muxer(StreamMuxerProtocol::getYamux)
            .protocol(Ping(size))
            .listen("/ip4/127.0.0.1/tcp/0")
            .build()
        try {
            client.start().get(5, TimeUnit.SECONDS)
            server.start().get(5, TimeUnit.SECONDS)
            val connection = client.network.connect(server.peerId, server.listenAddresses().single())
                .get(5, TimeUnit.SECONDS)
            val controller = connection.muxerSession().createStream(Ping(size)).controller.get(5, TimeUnit.SECONDS)
            // Serial calls force the second request to follow receipt of the first real reply.
            repeat(10) {
                assertThatCode {
                    assertThat(controller.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
                }.doesNotThrowAnyException()
            }
            assertThat(fragmentedRequests.get()).isEqualTo(1)
            assertThat(connection.closeFuture().isDone).isFalse()
        } finally {
            CompletableFuture.allOf(client.stop(), server.stop()).get(5, TimeUnit.SECONDS)
        }
    }
}
