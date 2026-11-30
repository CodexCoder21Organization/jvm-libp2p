package io.libp2p.mux.yamux

import io.libp2p.core.P2PChannel
import io.libp2p.core.P2PChannelHandler
import io.libp2p.core.Stream
import io.libp2p.core.dsl.host
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.mux.WriteBufferOverflowMuxerException
import io.libp2p.security.noise.NoiseXXSecureChannel
import io.libp2p.transport.implementation.StreamOverNetty
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelOutboundHandlerAdapter
import io.netty.channel.SimpleChannelInboundHandler
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.LogEvent
import org.apache.logging.log4j.core.Logger
import org.apache.logging.log4j.core.appender.AbstractAppender
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.Callable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class YamuxOverflowWarningCloseTcpTest {
    @Test
    fun `a failing summary appender cannot prevent connection unregistration`() {
        val protocol = "/test/yamux-overflow-warning-close/1.0.0"
        val limit = 4096
        val binding = object : StrictProtocolBinding<Stream>(
            protocol,
            object : P2PChannelHandler<Stream> {
                override fun initChannel(ch: P2PChannel): CompletableFuture<Stream> {
                    val stream = ch as Stream
                    stream.pushHandler(object : SimpleChannelInboundHandler<ByteBuf>() {
                        override fun channelRead0(ctx: ChannelHandlerContext, msg: ByteBuf) {}
                    })
                    return CompletableFuture.completedFuture(stream)
                }
            }
        ) {}
        val createHost = {
            host {
                transports { +::TcpTransport }
                secureChannels { add(::NoiseXXSecureChannel) }
                muxers { +StreamMuxerProtocol.getYamux(maxBufferedConnectionWrites = limit) }
                network { listen("/ip4/127.0.0.1/tcp/0") }
                protocols { +binding }
            }
        }
        val summary = CompletableFuture<String>()
        val logger = LogManager.getLogger(YamuxHandler::class.java) as Logger
        val appender = object : AbstractAppender("yamux-warning-close-failure", null, null, false, null) {
            override fun append(event: LogEvent) {
                val message = event.message.formattedMessage
                if (message.startsWith("Yamux queued write overflow warnings suppressed;")) {
                    summary.complete(message)
                    throw IllegalStateException("summary appender failure")
                }
            }
        }
        appender.start()
        logger.addAppender(appender)
        val server = createHost()
        val client = createHost()
        try {
            CompletableFuture.allOf(server.start(), client.start()).get(10, TimeUnit.SECONDS)
            val holder = client.newStream<Stream>(listOf(protocol), server.peerId, server.listenAddresses().first())
                .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            val parent = holder.nettyChannel.parent()
            val unregistered = CompletableFuture<Unit>()
            parent.pipeline().addLast(object : ChannelInboundHandlerAdapter() {
                override fun channelUnregistered(ctx: ChannelHandlerContext) {
                    unregistered.complete(Unit)
                    super.channelUnregistered(ctx)
                }
            })
            holder.pushHandler(object : ChannelOutboundHandlerAdapter() {
                override fun flush(ctx: ChannelHandlerContext) {}
            })
            val queuedBytes = limit - 512
            val retainedData = Unpooled.buffer(queuedBytes).writeZero(queuedBytes)
            val retainedWrite = holder.nettyChannel.eventLoop().submit(
                Callable { holder.writeAndFlushWithFuture(retainedData) }
            ).get(10, TimeUnit.SECONDS)
            assertFalse(retainedWrite.isDone)
            // Both rejections share a deliberately retained queue and the same parent.
            repeat(2) {
                val stream = client.newStream<Stream>(listOf(protocol), holder.connection)
                    .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
                val reason = "Yamux queued write exceeds connection limit; stream=${stream.nettyChannel.id().asLongText()}, " +
                    "queuedBytes=$queuedBytes, attemptedWriteBytes=1024, projectedBytes=${queuedBytes + 1024}, " +
                    "limitBytes=$limit. Resetting stream."
                val data = Unpooled.buffer(1024).writeZero(1024)
                val failure = assertThrows(ExecutionException::class.java) {
                    stream.writeAndFlushWithFuture(data).get(10, TimeUnit.SECONDS)
                }.cause
                assertInstanceOf(WriteBufferOverflowMuxerException::class.java, failure)
                assertEquals(reason, failure!!.message)
                stream.closeFuture().get(10, TimeUnit.SECONDS)
                assertEquals(0, data.refCnt())
            }
            holder.connection.close().get(10, TimeUnit.SECONDS)
            val expectedSummary = "Yamux queued write overflow warnings suppressed; " +
                "connection=${parent.id().asLongText()}, suppressedWarnings=1. Connection closed."
            assertEquals(expectedSummary, summary.get(10, TimeUnit.SECONDS), "The real appender must have thrown on the expected summary")
            parent.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            assertTrue(unregistered.isDone, "A summary logging failure must not prevent downstream connection unregistration")
            assertThrows(ExecutionException::class.java) { retainedWrite.get(10, TimeUnit.SECONDS) }
            assertEquals(0, retainedData.refCnt(), "The retained queue must be released despite the logging failure")
        } finally {
            try {
                CompletableFuture.allOf(client.stop(), server.stop()).get(10, TimeUnit.SECONDS)
            } finally {
                logger.removeAppender(appender)
                appender.stop()
            }
        }
    }
}
