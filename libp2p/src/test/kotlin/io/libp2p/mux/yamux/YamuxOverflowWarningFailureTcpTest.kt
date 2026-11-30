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
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.Callable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class YamuxOverflowWarningFailureTcpTest {
    @Test
    fun `a failing first warning appender cannot prevent stream reset or write cleanup`() {
        val protocol = "/test/yamux-overflow-warning-failure/1.0.0"
        val limit = 4096
        val remoteStream = CompletableFuture<Stream>()
        val binding = object : StrictProtocolBinding<Stream>(
            protocol,
            object : P2PChannelHandler<Stream> {
                override fun initChannel(ch: P2PChannel): CompletableFuture<Stream> {
                    val stream = ch as Stream
                    stream.pushHandler(object : SimpleChannelInboundHandler<ByteBuf>() {
                        override fun channelRead0(ctx: ChannelHandlerContext, msg: ByteBuf) {}
                    })
                    if (!stream.isInitiator) remoteStream.complete(stream)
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
        val expectedWarning = AtomicReference<String>()
        val warnings = CopyOnWriteArrayList<String>()
        val appenderFailure = IllegalStateException("first warning appender failure")
        val logger = LogManager.getLogger(YamuxHandler::class.java) as Logger
        val appender = object : AbstractAppender("yamux-first-warning-failure", null, null, false, null) {
            override fun append(event: LogEvent) {
                val message = event.message.formattedMessage
                if (message == expectedWarning.get()) {
                    warnings.add(message)
                    throw appenderFailure
                }
            }
        }
        appender.start()
        logger.addAppender(appender)
        val server = createHost()
        val client = createHost()
        try {
            CompletableFuture.allOf(server.start(), client.start()).get(10, TimeUnit.SECONDS)
            val stream = client.newStream<Stream>(listOf(protocol), server.peerId, server.listenAddresses().first())
                .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            val receiver = remoteStream.get(10, TimeUnit.SECONDS)
            val pipelineFailures = CopyOnWriteArrayList<Throwable>()
            stream.pushHandler(object : ChannelOutboundHandlerAdapter() {
                override fun flush(ctx: ChannelHandlerContext) {}
            })
            val observeFailures = {
                object : ChannelInboundHandlerAdapter() {
                    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                    override fun exceptionCaught(ctx: ChannelHandlerContext, cause: Throwable) {
                        pipelineFailures.add(cause)
                        super.exceptionCaught(ctx, cause)
                    }
                }
            }
            stream.pushHandler(observeFailures())
            stream.nettyChannel.parent().pipeline().addLast(observeFailures())
            val retainedData = List(2) { Unpooled.buffer(1792).writeZero(1792) }
            val rejectedData = Unpooled.buffer(1024).writeZero(1024)
            val reason = "Yamux queued write exceeds connection limit; stream=${stream.nettyChannel.id().asLongText()}, " +
                "queuedBytes=3584, attemptedWriteBytes=1024, projectedBytes=4608, " +
                "limitBytes=$limit. Resetting stream."
            expectedWarning.set(reason)
            val retainedWrites = stream.nettyChannel.eventLoop().submit(
                Callable { retainedData.map { stream.writeAndFlushWithFuture(it) } }
            ).get(10, TimeUnit.SECONDS)
            assertTrue(retainedWrites.none { it.isDone }, "Earlier unflushed writes must be pending before overflow")
            val rejectedWrite = stream.writeAndFlushWithFuture(rejectedData)
            val rejectedFailure = assertThrows(ExecutionException::class.java) {
                rejectedWrite.get(10, TimeUnit.SECONDS)
            }.cause
            // The completed write and event-loop barrier settle all synchronous overflow callbacks.
            stream.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            assertAll(
                { assertEquals(listOf(reason), warnings, "The real appender must throw on the complete first warning") },
                { assertTrue(stream.closeFuture().isDone, "Overflow must close the child despite the warning failure") },
                { assertFalse(stream.nettyChannel.isOpen, "Overflow must reset the child despite the warning failure") },
                { assertTrue(retainedWrites.all { it.isCompletedExceptionally }, "Overflow must fail every retained write despite the warning failure") },
                { retainedData.forEach { assertEquals(0, it.refCnt(), "Overflow must release every retained buffer despite the warning failure") } },
                { assertEquals(0, rejectedData.refCnt(), "Overflow must release the rejected buffer") },
                { assertInstanceOf(WriteBufferOverflowMuxerException::class.java, rejectedFailure) },
                { assertEquals(reason, rejectedFailure!!.message) },
                { assertTrue(pipelineFailures.isEmpty(), "A warning failure must not escape into either pipeline: $pipelineFailures") }
            )
            retainedWrites.forEach { write ->
                val failure = assertThrows(ExecutionException::class.java) { write.get(10, TimeUnit.SECONDS) }.cause
                assertSame(rejectedFailure, failure, "Earlier writes must retain the exact overflow cause")
                assertEquals(reason, failure!!.message)
            }
            val loggingFailures = rejectedFailure!!.suppressed.flatMap { failure ->
                generateSequence(failure) { it.cause }.toList()
            }
            assertTrue(loggingFailures.any { it === appenderFailure }, "The overflow cause must retain the logging failure without propagating it")
            receiver.closeFuture().get(10, TimeUnit.SECONDS)
            assertFalse(stream.connection.closeFuture().isDone, "The parent must remain usable after the child reset")
            val sibling = client.newStream<Stream>(listOf(protocol), stream.connection)
                .controller.get(10, TimeUnit.SECONDS)
            sibling.writeAndFlushWithFuture(Unpooled.buffer(1).writeByte(1)).get(10, TimeUnit.SECONDS)
            sibling.close().get(10, TimeUnit.SECONDS)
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
