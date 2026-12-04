package io.libp2p.core

import io.libp2p.core.dsl.HostBuilder
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.mux.yamux.YamuxFrame
import io.libp2p.protocol.PingBinding
import io.libp2p.protocol.PingController
import io.libp2p.protocol.PingProtocol
import io.libp2p.security.tls.TlsSecureChannel
import io.libp2p.transport.implementation.StreamOverNetty
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelDuplexHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelPromise
import io.netty.util.concurrent.Future
import io.netty.util.concurrent.PromiseCombiner
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class PingStreamFramingTest {
    @ParameterizedTest
    @ValueSource(ints = [32, 200 * 1024])
    fun `split replies complete default and large pings`(size: Int) {
        val splits = AtomicInteger()
        val client = framingHost()
        val server = HostBuilder()
            .transport(::TcpTransport)
            .secureChannel(TlsSecureChannel::ECDSA)
            .muxer(StreamMuxerProtocol::getYamux)
            .protocol(PingBinding(PingProtocol(size)))
            .listen("/ip4/127.0.0.1/tcp/0")
            .builderModifier { builder ->
                builder.debug.muxFramesHandler.addHandler { connection ->
                    connection.pushHandler(object : ChannelDuplexHandler() {
                        override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                            val data = (msg as? YamuxFrame)?.data
                            if (msg is YamuxFrame && data?.readableBytes() == size) {
                                splits.incrementAndGet()
                                val first = YamuxFrame(msg.id, msg.type, msg.flags, 1, data.retainedSlice(data.readerIndex(), 1))
                                val rest = YamuxFrame(msg.id, msg.type, emptySet(), (size - 1).toLong(), data.retainedSlice(data.readerIndex() + 1, size - 1))
                                msg.release()
                                val completion = PromiseCombiner(ctx.executor())
                                listOf<Future<*>>(ctx.write(first), ctx.write(rest)).forEach { completion.add(it) }
                                completion.finish(promise)
                            } else {
                                ctx.write(msg, promise)
                            }
                        }
                    })
                }
            }
            .build()
        withFramingHosts(client, server) {
            val (stream, controller) = openFramingPing(client, server, PingProtocol(size))
            // Each call consumes its reply before the next request; every reply is split on the wire.
            repeat(10) { assertFramingReply(controller.ping()) }
            assertThat(splits.get()).isEqualTo(10)
            assertThat(stream.connection.closeFuture().isDone).isFalse()
        }
    }

    @ParameterizedTest
    @ValueSource(ints = [32, 200 * 1024])
    fun `one combined reply completes two outstanding pings`(size: Int) {
        val combinedReplies = AtomicInteger()
        val serverProtocol = object : PingProtocol(size) {
            override fun onStartResponder(stream: Stream): CompletableFuture<PingController> {
                val payloads = ByteArray(2 * size)
                var received = 0
                val responder = object : PingResponder() {
                    override fun onMessage(stream: Stream, msg: ByteBuf) {
                        val count = msg.readableBytes()
                        msg.readBytes(payloads, received, count)
                        received += count
                        if (received == payloads.size) {
                            combinedReplies.incrementAndGet()
                            stream.writeAndFlush(Unpooled.wrappedBuffer(payloads))
                        }
                    }
                }
                stream.pushHandler(responder)
                return CompletableFuture.completedFuture(responder)
            }
        }
        val client = framingHost()
        val server = framingHost(serverProtocol)
        withFramingHosts(client, server) {
            val (stream, controller) = openFramingPing(client, server, PingProtocol(size))
            val first = controller.ping()
            val second = controller.ping()
            assertFramingReply(first)
            assertFramingReply(second)
            assertThat(combinedReplies.get()).isEqualTo(1)
            assertThat(stream.connection.closeFuture().isDone).isFalse()
        }
    }

    @Test
    fun `closing a partial reply fails its ping and leaves a sibling usable`() {
        val size = 32
        val replies = AtomicInteger()
        val serverProtocol = object : PingProtocol(size) {
            override fun onStartResponder(stream: Stream): CompletableFuture<PingController> {
                val responder = object : PingResponder() {
                    override fun onMessage(stream: Stream, msg: ByteBuf) {
                        if (replies.getAndIncrement() == 0) {
                            stream.writeAndFlush(msg.readRetainedSlice(size - 1))
                        } else {
                            super.onMessage(stream, msg)
                        }
                    }
                }
                stream.pushHandler(responder)
                return CompletableFuture.completedFuture(responder)
            }
        }
        val client = framingHost()
        val server = framingHost(serverProtocol)
        withFramingHosts(client, server) {
            val (stream, controller) = openFramingPing(client, server, PingProtocol(size))
            val partialReceived = CompletableFuture<Unit>()
            (stream as StreamOverNetty).nettyChannel.pipeline().addFirst(object : ChannelInboundHandlerAdapter() {
                var bytes = 0
                override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
                    bytes += (msg as ByteBuf).readableBytes()
                    ctx.fireChannelRead(msg)
                    if (bytes == size - 1) partialReceived.complete(Unit)
                }
            })
            val pending = controller.ping()
            partialReceived.get(5, TimeUnit.SECONDS)
            assertThat(pending.isDone).isFalse()
            stream.close().get(5, TimeUnit.SECONDS)
            val failure = assertThrows(ExecutionException::class.java) { pending.get(5, TimeUnit.SECONDS) }
            assertThat(failure.cause)
                .isExactlyInstanceOf(ConnectionClosedException::class.java)
                .hasMessage("Connection is closed")
            val sibling = stream.connection.muxerSession().createStream(PingBinding(PingProtocol(size)))
                .controller.get(5, TimeUnit.SECONDS)
            assertFramingReply(sibling.ping())
            assertThat(stream.connection.closeFuture().isDone).isFalse()
        }
    }

    @Test
    fun `a binding can configure later streams without changing an existing stream size`() {
        val clientProtocol = PingProtocol(32)
        val serverProtocol = PingProtocol(32)
        val client = framingHost()
        val server = framingHost(serverProtocol)
        withFramingHosts(client, server) {
            val (firstStream, first) = openFramingPing(client, server, clientProtocol)
            assertFramingReply(first.ping())
            clientProtocol.pingSize = 37
            serverProtocol.pingSize = 37
            val (_, second) = openFramingPing(client, server, clientProtocol)
            assertFramingReply(second.ping())
            assertFramingReply(first.ping())
            assertThat(firstStream.connection.closeFuture().isDone).isFalse()
        }
    }
}

private fun framingHost(protocol: PingProtocol? = null): Host {
    val builder = HostBuilder()
        .transport(::TcpTransport)
        .secureChannel(TlsSecureChannel::ECDSA)
        .muxer(StreamMuxerProtocol::getYamux)
    if (protocol != null) builder.protocol(PingBinding(protocol)).listen("/ip4/127.0.0.1/tcp/0")
    return builder.build()
}

private fun withFramingHosts(client: Host, server: Host, action: () -> Unit) {
    try {
        client.start().get(5, TimeUnit.SECONDS)
        server.start().get(5, TimeUnit.SECONDS)
        action()
    } finally {
        CompletableFuture.allOf(client.stop(), server.stop()).get(5, TimeUnit.SECONDS)
    }
}

private fun openFramingPing(client: Host, server: Host, protocol: PingProtocol): Pair<Stream, PingController> {
    val connection = client.network.connect(server.peerId, server.listenAddresses().single()).get(5, TimeUnit.SECONDS)
    val opening = connection.muxerSession().createStream(PingBinding(protocol))
    return opening.stream.get(5, TimeUnit.SECONDS) to opening.controller.get(5, TimeUnit.SECONDS)
}

private fun assertFramingReply(reply: CompletableFuture<Long>) {
    assertThatCode { assertThat(reply.get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0) }
        .doesNotThrowAnyException()
}
