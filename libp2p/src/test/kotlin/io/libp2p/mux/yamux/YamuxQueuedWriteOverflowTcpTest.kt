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
import io.netty.channel.ChannelOutboundHandlerAdapter
import io.netty.channel.SimpleChannelInboundHandler
import org.apache.logging.log4j.Level
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.LogEvent
import org.apache.logging.log4j.core.Logger
import org.apache.logging.log4j.core.appender.AbstractAppender
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.io.ByteArrayOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class YamuxQueuedWriteOverflowTcpTest {
    @ParameterizedTest
    @ValueSource(ints = [0, 7_600_000, 10 * 1024 * 1024])
    fun `overflow reports its reason to pending writers and logs once`(queuedBytes: Int) {
        val protocol = "/test/yamux-queued-write-overflow/1.0.0"
        val pauseFirstReceiver = AtomicBoolean(true)
        val siblingPayload = ByteArray(513) { it.toByte() }
        val receivedSibling = CompletableFuture<ByteArray>()
        val binding = object : StrictProtocolBinding<Stream>(
            protocol,
            object : P2PChannelHandler<Stream> {
                override fun initChannel(ch: P2PChannel): CompletableFuture<Stream> {
                    val stream = ch as StreamOverNetty
                    // No receive credit is returned, so a large accepted write stays pending.
                    if (!stream.isInitiator && pauseFirstReceiver.compareAndSet(true, false)) {
                        stream.nettyChannel.config().isAutoRead = false
                    }
                    val received = ByteArrayOutputStream()
                    stream.pushHandler(object : SimpleChannelInboundHandler<ByteBuf>() {
                        override fun channelRead0(ctx: ChannelHandlerContext, msg: ByteBuf) {
                            val bytes = ByteArray(msg.readableBytes())
                            msg.readBytes(bytes)
                            received.write(bytes)
                            if (!stream.isInitiator && received.size() >= siblingPayload.size) {
                                receivedSibling.complete(received.toByteArray())
                            }
                        }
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
        val appender = object : AbstractAppender("yamux-overflow-$queuedBytes", null, null, false, null) {
            override fun append(event: LogEvent) {
                events.add(event.toImmutable())
            }
        }
        appender.start()
        logger.addAppender(appender)
        val server = createHost()
        val client = createHost()
        try {
            server.start().get(10, TimeUnit.SECONDS)
            client.start().get(10, TimeUnit.SECONDS)
            val stream = client.newStream<Stream>(listOf(protocol), server.peerId, server.listenAddresses().first())
                .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            if (queuedBytes == DEFAULT_MAX_BUFFERED_CONNECTION_WRITES) {
                stream.pushHandler(object : ChannelOutboundHandlerAdapter() {
                    // Exercise the inclusive child queue boundary without sending parent frames.
                    override fun flush(ctx: ChannelHandlerContext) {}
                })
            }
            val attemptedBytes = when (queuedBytes) {
                0 -> DEFAULT_MAX_BUFFERED_CONNECTION_WRITES + 1
                DEFAULT_MAX_BUFFERED_CONNECTION_WRITES -> 1
                else -> queuedBytes
            }
            val firstData = if (queuedBytes == 0) null else Unpooled.buffer(queuedBytes).writeZero(queuedBytes)
            val overflowData = Unpooled.buffer(attemptedBytes).writeZero(attemptedBytes)
            var firstWrite: CompletableFuture<Unit>? = null
            val reenteredWrite = CompletableFuture<CompletableFuture<Unit>>()
            lateinit var overflowWrite: CompletableFuture<Unit>
            val streamId = stream.nettyChannel.id().asLongText()
            val expected = "Yamux queued write exceeds connection limit; stream=$streamId, " +
                "queuedBytes=$queuedBytes, attemptedWriteBytes=$attemptedBytes, " +
                "projectedBytes=${queuedBytes.toLong() + attemptedBytes}, " +
                "limitBytes=$DEFAULT_MAX_BUFFERED_CONNECTION_WRITES. Resetting stream."
            stream.nettyChannel.eventLoop().submit(
                Callable {
                    if (firstData != null) {
                        firstWrite = stream.writeAndFlushWithFuture(firstData)
                        assertFalse(firstWrite!!.isDone, "The first buffer must remain pending without receive credit")
                        firstWrite!!.whenComplete { _, _ ->
                            // A caller can write and close again while its pending write is failed.
                            reenteredWrite.complete(stream.writeAndFlushWithFuture(Unpooled.buffer(1).writeByte(1)))
                            stream.close()
                        }
                    }
                    overflowWrite = stream.writeAndFlushWithFuture(overflowData)
                }
            ).get(10, TimeUnit.SECONDS)
            val overflowFailure = writeFailure(overflowWrite)
            val firstFailure = firstWrite?.let(::writeFailure)
            val reenteredFailure = firstWrite?.let {
                writeFailure(reenteredWrite.get(10, TimeUnit.SECONDS))
            }
            stream.closeFuture().get(10, TimeUnit.SECONDS)
            // A barrier observes the completed close and all diagnostics from this write.
            stream.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            val logs = events.filter { it.message.formattedMessage.contains(streamId) }
            assertAll(
                { assertInstanceOf(WriteBufferOverflowMuxerException::class.java, overflowFailure) },
                { assertEquals(expected, overflowFailure.message) },
                {
                    if (firstWrite != null) {
                        assertInstanceOf(WriteBufferOverflowMuxerException::class.java, firstFailure)
                        assertSame(overflowFailure, firstFailure, "Pending writes must retain the overflow reason")
                        assertSame(overflowFailure, reenteredFailure, "Reentrant writes must retain the terminal reason")
                    }
                },
                { assertEquals(listOf(expected), logs.map { it.message.formattedMessage }) },
                { assertTrue(logs.all { it.level == Level.WARN }) },
                { assertEquals(0, overflowData.refCnt(), "Rejected buffer must be released") },
                { if (firstData != null) assertEquals(0, firstData.refCnt(), "Retained buffer must be released") }
            )
            if (queuedBytes == DEFAULT_MAX_BUFFERED_CONNECTION_WRITES) {
                // The reset frame itself crosses the existing parent budget with a full unflushed
                // child queue. Preserve that close policy, but keep the child overflow as its cause.
                stream.connection.closeFuture().get(10, TimeUnit.SECONDS)
            } else {
                assertFalse(stream.connection.closeFuture().isDone, "Overflow must reset only the offending stream")
                val sibling = client.newStream<Stream>(listOf(protocol), stream.connection)
                    .controller.get(10, TimeUnit.SECONDS)
                sibling.writeAndFlushWithFuture(Unpooled.wrappedBuffer(siblingPayload)).get(10, TimeUnit.SECONDS)
                assertArrayEquals(siblingPayload, receivedSibling.get(10, TimeUnit.SECONDS), "Sibling payload must arrive intact and in order")
                sibling.close().get(10, TimeUnit.SECONDS)
            }
            assertEquals(listOf(expected), events.filter { it.message.formattedMessage.contains(streamId) }.map { it.message.formattedMessage })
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

private fun writeFailure(write: CompletableFuture<Unit>): Throwable {
    val failure = try {
        write.get(10, TimeUnit.SECONDS)
        null
    } catch (expected: ExecutionException) {
        expected.cause
    }
    assertNotNull(failure, "A write on the overflowing stream must fail")
    return failure!!
}
