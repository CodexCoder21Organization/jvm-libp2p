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
import io.netty.channel.SimpleChannelInboundHandler
import org.apache.logging.log4j.Level
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.LogEvent
import org.apache.logging.log4j.core.Logger
import org.apache.logging.log4j.core.appender.AbstractAppender
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class YamuxOverflowWarningConnectionsTcpTest {
    @Test
    fun `live connections own independent overflow warning allowances and close summaries`() {
        val protocol = "/test/yamux-overflow-warning-connections/1.0.0"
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
        val appender = object : AbstractAppender("yamux-warning-connections", null, null, false, null) {
            override fun append(event: LogEvent) {
                if (event.level == Level.WARN) events.add(event.toImmutable())
            }
        }
        appender.start()
        logger.addAppender(appender)
        val firstServer = createHost()
        val secondServer = createHost()
        val client = createHost()
        try {
            CompletableFuture.allOf(firstServer.start(), secondServer.start(), client.start()).get(10, TimeUnit.SECONDS)
            val first = client.newStream<Stream>(listOf(protocol), firstServer.peerId, firstServer.listenAddresses().first())
                .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            val second = client.newStream<Stream>(listOf(protocol), secondServer.peerId, secondServer.listenAddresses().first())
                .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            val firstParent = first.nettyChannel.parent()
            val secondParent = second.nettyChannel.parent()
            assertNotEquals(firstParent.id(), secondParent.id())
            val unregistered = listOf(firstParent, secondParent).map { parent ->
                CompletableFuture<Unit>().also { completed ->
                    parent.pipeline().addLast(object : ChannelInboundHandlerAdapter() {
                        override fun channelUnregistered(ctx: ChannelHandlerContext) {
                            completed.complete(Unit)
                            super.channelUnregistered(ctx)
                        }
                    })
                }
            }
            fun reject(stream: StreamOverNetty): String {
                val size = DEFAULT_MAX_BUFFERED_CONNECTION_WRITES + 1
                val reason = "Yamux queued write exceeds connection limit; stream=${stream.nettyChannel.id().asLongText()}, " +
                    "queuedBytes=0, attemptedWriteBytes=$size, projectedBytes=$size, " +
                    "limitBytes=$DEFAULT_MAX_BUFFERED_CONNECTION_WRITES. Resetting stream."
                val data = Unpooled.buffer(size).writeZero(size)
                val failure = assertThrows(ExecutionException::class.java) {
                    stream.writeAndFlushWithFuture(data).get(10, TimeUnit.SECONDS)
                }.cause
                assertInstanceOf(WriteBufferOverflowMuxerException::class.java, failure)
                assertEquals(reason, failure!!.message)
                stream.closeFuture().get(10, TimeUnit.SECONDS)
                stream.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
                assertEquals(0, data.refCnt())
                assertFalse(stream.connection.closeFuture().isDone)
                return reason
            }
            val firstReason = reject(first)
            val secondReason = reject(second)
            val initialWarnings = listOf(firstReason, secondReason)
            assertEquals(initialWarnings, events.map { it.message.formattedMessage }, "Each live parent must get its own first warning")
            reject(
                client.newStream<Stream>(listOf(protocol), first.connection)
                    .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            )
            assertEquals(initialWarnings, events.map { it.message.formattedMessage })
            second.connection.close().get(10, TimeUnit.SECONDS)
            unregistered[1].get(10, TimeUnit.SECONDS)
            secondParent.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            assertEquals(initialWarnings, events.map { it.message.formattedMessage }, "Closing a connection with no suppressed warnings adds no summary")
            reject(
                client.newStream<Stream>(listOf(protocol), first.connection)
                    .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            )
            assertEquals(initialWarnings, events.map { it.message.formattedMessage }, "Closing another parent must not reset this parent's warning allowance")
            first.connection.close().get(10, TimeUnit.SECONDS)
            unregistered[0].get(10, TimeUnit.SECONDS)
            firstParent.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            val summary = "Yamux queued write overflow warnings suppressed; " +
                "connection=${firstParent.id().asLongText()}, suppressedWarnings=2. Connection closed."
            assertEquals(initialWarnings + summary, events.map { it.message.formattedMessage })
        } finally {
            try {
                CompletableFuture.allOf(client.stop(), firstServer.stop(), secondServer.stop()).get(10, TimeUnit.SECONDS)
            } finally {
                logger.removeAppender(appender)
                appender.stop()
            }
        }
    }
}
