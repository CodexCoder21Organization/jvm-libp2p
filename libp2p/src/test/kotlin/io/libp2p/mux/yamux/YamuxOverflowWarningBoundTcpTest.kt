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
import org.apache.logging.log4j.Level
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.LogEvent
import org.apache.logging.log4j.core.Logger
import org.apache.logging.log4j.core.appender.AbstractAppender
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.concurrent.Callable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class YamuxOverflowWarningBoundTcpTest {
    @ParameterizedTest
    @ValueSource(ints = [0, 1, 100])
    fun `overflow warnings are bounded per connection and summarize suppressed warnings on close`(rejectedStreams: Int) {
        val protocol = "/test/yamux-overflow-warning-bound/1.0.0"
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
                muxers { +StreamMuxerProtocol.getYamux() }
                network { listen("/ip4/127.0.0.1/tcp/0") }
                protocols { +binding }
            }
        }
        val events = CopyOnWriteArrayList<LogEvent>()
        val logger = LogManager.getLogger(YamuxHandler::class.java) as Logger
        val appender = object : AbstractAppender("yamux-warning-bound-$rejectedStreams", null, null, false, null) {
            override fun append(event: LogEvent) {
                if (event.level == Level.WARN) events.add(event.toImmutable())
            }
        }
        appender.start()
        logger.addAppender(appender)
        val server = createHost()
        val client = createHost()
        try {
            server.start().get(10, TimeUnit.SECONDS)
            client.start().get(10, TimeUnit.SECONDS)
            // Close each parent before opening the next: warning suppression belongs to a
            // connection lifetime, not a logger, host, or peer lifetime.
            repeat(2) {
                val start = events.size
                val holder = client.newStream<Stream>(listOf(protocol), server.peerId, server.listenAddresses().first())
                    .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
                val parent = holder.nettyChannel.parent()
                val connectionId = parent.id().asLongText()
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
                val queuedBytes = DEFAULT_MAX_BUFFERED_CONNECTION_WRITES - 512
                val retainedData = Unpooled.buffer(queuedBytes).writeZero(queuedBytes)
                val retainedWrite = holder.nettyChannel.eventLoop().submit(
                    Callable { holder.writeAndFlushWithFuture(retainedData) }
                ).get(10, TimeUnit.SECONDS)
                assertFalse(retainedWrite.isDone, "The unflushed holder must keep the connection under pressure")
                var firstReason: String? = null
                // Deliberately sequential: every rejection must see the same retained queue,
                // with no pending negotiation/control writes left from the preceding stream.
                repeat(rejectedStreams) {
                    val stream = client.newStream<Stream>(listOf(protocol), holder.connection)
                        .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
                    assertSame(holder.connection, stream.connection)
                    val streamId = stream.nettyChannel.id().asLongText()
                    val reason = "Yamux queued write exceeds connection limit; stream=$streamId, " +
                        "queuedBytes=$queuedBytes, attemptedWriteBytes=1024, " +
                        "projectedBytes=${queuedBytes.toLong() + 1024}, " +
                        "limitBytes=$DEFAULT_MAX_BUFFERED_CONNECTION_WRITES. Resetting stream."
                    if (firstReason == null) firstReason = reason
                    val data = Unpooled.buffer(1024).writeZero(1024)
                    val write = stream.writeAndFlushWithFuture(data)
                    val failure = assertThrows(ExecutionException::class.java) { write.get(10, TimeUnit.SECONDS) }.cause
                    assertInstanceOf(WriteBufferOverflowMuxerException::class.java, failure)
                    assertEquals(reason, failure!!.message, "Every rejected writer must retain its full individual reason")
                    stream.closeFuture().get(10, TimeUnit.SECONDS)
                    assertEquals(0, data.refCnt(), "Every rejected buffer must be released")
                    assertFalse(retainedWrite.isDone, "Rejecting siblings must not release the holder's queue")
                    assertFalse(holder.connection.closeFuture().isDone, "The same parent must remain usable")
                }
                parent.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
                val firstWarnings = if (firstReason == null) emptyList() else listOf(firstReason)
                assertEquals(firstWarnings, events.drop(start).map { it.message.formattedMessage }, "Sustained overflow must emit at most one immediate WARN per connection")
                holder.connection.close().get(10, TimeUnit.SECONDS)
                holder.connection.close().get(10, TimeUnit.SECONDS)
                unregistered.get(10, TimeUnit.SECONDS)
                parent.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
                assertThrows(ExecutionException::class.java) { retainedWrite.get(10, TimeUnit.SECONDS) }
                assertEquals(0, retainedData.refCnt(), "Closing the parent must release the retained queue")
                val summary = "Yamux queued write overflow warnings suppressed; connection=$connectionId, " +
                    "suppressedWarnings=${rejectedStreams - 1}. Connection closed."
                val expectedWarnings = if (rejectedStreams <= 1) firstWarnings else firstWarnings + summary
                assertEquals(expectedWarnings, events.drop(start).map { it.message.formattedMessage }, "Close must report the suppressed count exactly once")
            }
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
