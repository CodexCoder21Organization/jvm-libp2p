package io.libp2p.core

import io.libp2p.core.dsl.HostBuilder
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.etc.util.netty.mux.RemoteWriteClosed
import io.libp2p.mux.yamux.YamuxFrame
import io.libp2p.protocol.Ping
import io.libp2p.protocol.PingBinding
import io.libp2p.protocol.PingProtocol
import io.libp2p.security.tls.TlsSecureChannel
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelDuplexHandler
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelPromise
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.ByteArrayOutputStream
import java.util.Random
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.function.Consumer

class PingResponderCloseTest {
    @ParameterizedTest
    @CsvSource("32, 1, 0", "64, 17, 0", "32, 1, 7")
    fun `responder echoes split and combined requests and releases a final partial request`(
        completeBytes: Int,
        splitAt: Int,
        partialBytes: Int
    ) {
        val responderStream = CompletableFuture<Stream>()
        val deliveredSizes = CopyOnWriteArrayList<Int>()
        val buffers = CopyOnWriteArrayList<ByteBuf>()
        val received = ByteArrayOutputStream()
        val allEchoed = CompletableFuture<Unit>()
        val totalBytes = completeBytes + partialBytes
        val serverProtocol = object : PingProtocol() {
            override fun initProtocolStream(stream: Stream) {
                if (!responderStream.complete(stream)) {
                    super.initProtocolStream(stream)
                    return
                }
                stream.pushHandler(object : ChannelInboundHandlerAdapter() {
                    val complete = ByteArray(completeBytes)
                    var count = 0
                    override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
                        val input = msg as ByteBuf
                        try {
                            if (count < completeBytes) {
                                val amount = minOf(input.readableBytes(), completeBytes - count)
                                input.readBytes(complete, count, amount)
                                count += amount
                                if (count == completeBytes) {
                                    listOf(complete.copyOfRange(0, splitAt), complete.copyOfRange(splitAt, completeBytes)).forEach { bytes ->
                                        deliveredSizes.add(bytes.size)
                                        val fragment = Unpooled.wrappedBuffer(bytes)
                                        buffers.add(fragment)
                                        ctx.fireChannelRead(fragment)
                                    }
                                }
                            }
                            if (input.isReadable) {
                                deliveredSizes.add(input.readableBytes())
                                val fragment = input.readRetainedSlice(input.readableBytes())
                                buffers.add(fragment)
                                ctx.fireChannelRead(fragment)
                            }
                        } finally {
                            input.release()
                        }
                    }
                })
                super.initProtocolStream(stream)
            }
        }
        val clientProtocol = object : PingProtocol() {
            override fun initProtocolStream(stream: Stream) {
                stream.pushHandler(object : ChannelInboundHandlerAdapter() {
                    override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
                        val input = msg as ByteBuf
                        val bytes = ByteArray(input.readableBytes())
                        input.getBytes(input.readerIndex(), bytes)
                        buffers.add(input)
                        received.write(bytes)
                        ctx.fireChannelRead(msg)
                        if (received.size() == totalBytes) allEchoed.complete(Unit)
                    }
                })
                super.initProtocolStream(stream)
            }
        }.apply { random = Random(7) }
        val client = responderHost()
        val server = responderHost(serverProtocol)
        try {
            client.start().get(5, TimeUnit.SECONDS)
            server.start().get(5, TimeUnit.SECONDS)
            val connection = client.network.connect(server.peerId, server.listenAddresses().single()).get(5, TimeUnit.SECONDS)
            val opening = connection.muxerSession().createStream(PingBinding(clientProtocol))
            val stream = opening.stream.get(5, TimeUnit.SECONDS)
            val controller = opening.controller.get(5, TimeUnit.SECONDS)
            val replies = List(completeBytes / 32) { controller.ping() }
            replies.forEach { assertThat(it.get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0) }
            val expected = ByteArrayOutputStream()
            val source = Random(7)
            repeat(completeBytes / 32) { expected.write(ByteArray(32).also(source::nextBytes)) }
            val partial = ByteArray(partialBytes) { (it + 100).toByte() }
            if (partial.isNotEmpty()) {
                expected.write(partial)
                stream.writeAndFlushWithFuture(Unpooled.wrappedBuffer(partial)).get(5, TimeUnit.SECONDS)
            }
            stream.closeWrite().get(5, TimeUnit.SECONDS)
            allEchoed.get(5, TimeUnit.SECONDS)
            assertThatCode { stream.closeFuture().get(5, TimeUnit.SECONDS) }.doesNotThrowAnyException()
            responderStream.get(5, TimeUnit.SECONDS).closeFuture().get(5, TimeUnit.SECONDS)
            assertThat(received.toByteArray()).containsExactly(*expected.toByteArray())
            assertThat(deliveredSizes).containsExactlyElementsOf(
                listOf(splitAt, completeBytes - splitAt) + if (partialBytes == 0) emptyList() else listOf(partialBytes)
            )
            assertThat(buffers).allSatisfy(Consumer { assertThat(it.refCnt()).isZero() })
            val sibling = connection.muxerSession().createStream(Ping()).controller.get(5, TimeUnit.SECONDS)
            assertThat(sibling.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
            assertThat(connection.closeFuture().isDone).isFalse()
        } finally {
            CompletableFuture.allOf(client.stop(), server.stop()).get(5, TimeUnit.SECONDS)
        }
    }

    @Test
    fun `responder closes after peer write EOF and pending reply drains`() {
        val responderStream = CompletableFuture<Stream>()
        val eofHandled = CompletableFuture<Unit>()
        val heldReply = CompletableFuture<() -> Unit>()
        val buffers = CopyOnWriteArrayList<ByteBuf>()
        val protocol = object : PingProtocol() {
            override fun initProtocolStream(stream: Stream) {
                responderStream.complete(stream)
                stream.pushHandler(object : ChannelInboundHandlerAdapter() {
                    override fun userEventTriggered(ctx: ChannelHandlerContext, evt: Any) {
                        ctx.fireUserEventTriggered(evt)
                        if (evt == RemoteWriteClosed) eofHandled.complete(Unit)
                    }
                })
                super.initProtocolStream(stream)
            }
        }
        val client = responderHost()
        val server = HostBuilder()
            .transport(::TcpTransport)
            .secureChannel(TlsSecureChannel::ECDSA)
            .muxer(StreamMuxerProtocol::getYamux)
            .protocol(PingBinding(protocol))
            .listen("/ip4/127.0.0.1/tcp/0")
            .builderModifier { builder ->
                builder.debug.muxFramesHandler.addHandler { connection ->
                    connection.pushHandler(object : ChannelDuplexHandler() {
                        var replies = 0
                        var pending: ChannelPromise? = null
                        override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                            val data = (msg as? YamuxFrame)?.data
                            if (data != null && data.readableBytes() == 32) {
                                buffers.add(data)
                                replies++
                                if (replies == 2) {
                                    pending = promise
                                    val transport = ctx.newPromise()
                                    transport.addListener { result ->
                                        if (result.isSuccess) {
                                            heldReply.complete { ctx.executor().execute { promise.trySuccess() } }
                                        } else {
                                            promise.tryFailure(result.cause())
                                            heldReply.completeExceptionally(result.cause())
                                        }
                                    }
                                    ctx.write(msg, transport)
                                    return
                                }
                            }
                            ctx.write(msg, promise)
                        }

                        override fun channelInactive(ctx: ChannelHandlerContext) {
                            pending?.tryFailure(ConnectionClosedException())
                            ctx.fireChannelInactive()
                        }
                    })
                }
            }
            .build()
        try {
            client.start().get(5, TimeUnit.SECONDS)
            server.start().get(5, TimeUnit.SECONDS)
            val connection = client.network.connect(server.peerId, server.listenAddresses().single()).get(5, TimeUnit.SECONDS)
            val opening = connection.muxerSession().createStream(Ping())
            val stream = opening.stream.get(5, TimeUnit.SECONDS)
            val controller = opening.controller.get(5, TimeUnit.SECONDS)
            assertThat(controller.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
            val secondReply = controller.ping()
            val releaseReply = heldReply.get(5, TimeUnit.SECONDS)
            assertThat(secondReply.get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
            stream.closeWrite().get(5, TimeUnit.SECONDS)
            eofHandled.get(5, TimeUnit.SECONDS)
            assertThat(stream.closeFuture().isDone).isFalse()
            assertThat(responderStream.get(5, TimeUnit.SECONDS).closeFuture().isDone).isFalse()
            releaseReply()
            assertThatCode { stream.closeFuture().get(5, TimeUnit.SECONDS) }.doesNotThrowAnyException()
            responderStream.get(5, TimeUnit.SECONDS).closeFuture().get(5, TimeUnit.SECONDS)
            assertThat(buffers).allSatisfy(Consumer { assertThat(it.refCnt()).isZero() })
            val sibling = connection.muxerSession().createStream(Ping()).controller.get(5, TimeUnit.SECONDS)
            assertThat(sibling.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
            assertThat(connection.closeFuture().isDone).isFalse()
        } finally {
            CompletableFuture.allOf(client.stop(), server.stop()).get(5, TimeUnit.SECONDS)
        }
    }
}

private fun responderHost(protocol: PingProtocol? = null): Host {
    val builder = HostBuilder()
        .transport(::TcpTransport)
        .secureChannel(TlsSecureChannel::ECDSA)
        .muxer(StreamMuxerProtocol::getYamux)
    if (protocol != null) builder.protocol(PingBinding(protocol)).listen("/ip4/127.0.0.1/tcp/0")
    return builder.build()
}
