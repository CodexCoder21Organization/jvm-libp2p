package io.libp2p.mux.yamux

import io.libp2p.core.ConnectionClosedException
import io.libp2p.core.P2PChannel
import io.libp2p.core.P2PChannelHandler
import io.libp2p.core.Stream
import io.libp2p.core.dsl.host
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.protocol.PingBinding
import io.libp2p.protocol.PingController
import io.libp2p.protocol.PingProtocol
import io.libp2p.protocol.ProtocolMessageHandler
import io.libp2p.security.plaintext.PlaintextInsecureChannel
import io.libp2p.transport.implementation.ConnectionOverNetty
import io.libp2p.transport.implementation.StreamOverNetty
import io.libp2p.transport.tcp.TcpTransport
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.channel.ChannelOption
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.LogEvent
import org.apache.logging.log4j.core.Logger
import org.apache.logging.log4j.core.appender.AbstractAppender
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.nio.channels.ClosedChannelException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class YamuxResetDiagnosticsTcpTest {
    @Test
    fun `TCP reset reports original diagnostics while failing pending work then permits reconnect`() {
        val protocol = "/test/yamux-reset-diagnostics/1.0.0"
        val received = CompletableFuture<StreamOverNetty>()
        val requestReceived = CompletableFuture<Stream>()
        val requests = AtomicInteger()
        val ping =
            PingBinding(
                object : PingProtocol() {
                    override fun onStartResponder(stream: Stream): CompletableFuture<PingController> {
                        stream.pushHandler(
                            object : ProtocolMessageHandler<ByteBuf> {
                                override fun onMessage(
                                    stream: Stream,
                                    msg: ByteBuf
                                ) {
                                    if (requests.incrementAndGet() == 1) {
                                        requestReceived.complete(stream)
                                    } else {
                                        stream.writeAndFlush(msg.retain())
                                    }
                                }
                            }
                        )
                        return CompletableFuture.completedFuture(PingResponder())
                    }
                }
            )
        val binding =
            object : StrictProtocolBinding<Stream>(
                protocol,
                object : P2PChannelHandler<Stream> {
                    override fun initChannel(ch: P2PChannel): CompletableFuture<Stream> {
                        val stream = ch as StreamOverNetty
                        if (!stream.isInitiator) {
                            stream.nettyChannel.config().isAutoRead = false
                            received.complete(stream)
                        }
                        return CompletableFuture.completedFuture(stream)
                    }
                }
            ) {}
        val createHost = {
            host {
                transports { +::TcpTransport }
                secureChannels { add(::PlaintextInsecureChannel) }
                muxers { +StreamMuxerProtocol.getYamux() }
                network { listen("/ip4/127.0.0.1/tcp/0") }
                protocols {
                    +binding
                    +ping
                }
            }
        }
        val server = createHost()
        val client = createHost()
        val payload = Unpooled.buffer(INITIAL_WINDOW_SIZE + 1).writeZero(INITIAL_WINDOW_SIZE + 1)
        val transportError = CompletableFuture<Triple<Throwable, String?, List<StackTraceElement>>>()
        val reportedError = CompletableFuture<Triple<Throwable, String?, List<StackTraceElement>>>()
        val logger = LogManager.getRootLogger() as Logger
        val appender =
            object : AbstractAppender("yamux-reset-${java.util.UUID.randomUUID()}", null, null, false, null) {
                override fun append(event: LogEvent) {
                    val cause = event.thrown ?: return
                    if (cause === transportError.getNow(null)?.first) {
                        // Snapshot at reporting time: a later change to Throwable must not alter the evidence.
                        reportedError.complete(Triple(cause, cause.message, cause.stackTrace.toList()))
                    }
                }
            }
        try {
            appender.start()
            logger.addAppender(appender)
            server.start().get(10, TimeUnit.SECONDS)
            client.start().get(10, TimeUnit.SECONDS)
            val outgoing =
                client.newStream<Stream>(listOf(protocol), server.peerId, server.listenAddresses().first())
                    .controller.get(10, TimeUnit.SECONDS) as StreamOverNetty
            val incoming = received.get(10, TimeUnit.SECONDS)
            val parent = outgoing.connection as ConnectionOverNetty
            val remoteParent = incoming.connection as ConnectionOverNetty
            parent.nettyChannel.pipeline().addFirst(
                object : ChannelInboundHandlerAdapter() {
                    @Deprecated("Deprecated in Java")
                    override fun exceptionCaught(
                        ctx: ChannelHandlerContext,
                        cause: Throwable
                    ) {
                        transportError.complete(Triple(cause, cause.message, cause.stackTrace.toList()))
                        ctx.fireExceptionCaught(cause)
                    }
                }
            )
            parent.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            val write = outgoing.writeAndFlushWithFuture(payload.retain())
            outgoing.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            assertFalse(write.isDone, "The last byte must be waiting for receive credit")
            val opened = client.newStream<PingController>(listOf("/ipfs/ping/1.0.0"), parent)
            val controller = opened.controller.get(10, TimeUnit.SECONDS)
            val pingStream = opened.stream.get(10, TimeUnit.SECONDS)
            val call = controller.ping()
            val remotePing = requestReceived.get(10, TimeUnit.SECONDS)
            assertFalse(call.isDone, "Receipt without a reply must leave Ping pending")

            assertTrue(remoteParent.nettyChannel.config().setOption(ChannelOption.SO_LINGER, 0))
            remoteParent.close().get(10, TimeUnit.SECONDS)
            val original = transportError.get(10, TimeUnit.SECONDS)
            assertInstanceOf(IOException::class.java, original.first)
            assertFalse(original.second.isNullOrBlank(), "The real socket reset must supply a diagnostic message")
            assertTrue(original.third.isNotEmpty(), "The real socket reset must supply a diagnostic stack")
            parent.closeFuture().get(10, TimeUnit.SECONDS)
            parent.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
            assertTrue(reportedError.isDone, "The original transport failure must be reported")
            val reported = reportedError.getNow(null)
            assertSame(original.first, reported.first, "The original transport failure must be reported")
            assertEquals(original.second, reported.second, "Reporting must preserve the complete transport message")
            assertEquals(original.third, reported.third, "Reporting must preserve the complete transport stack")
            val writeFailure = assertThrows(ExecutionException::class.java) { write.get(10, TimeUnit.SECONDS) }.cause
            assertInstanceOf(ClosedChannelException::class.java, writeFailure)
            assertEquals(null, writeFailure!!.message)
            val pingFailure = assertThrows(ExecutionException::class.java) { call.get(10, TimeUnit.SECONDS) }.cause
            assertInstanceOf(ConnectionClosedException::class.java, pingFailure)
            assertEquals("Connection is closed", pingFailure!!.message)
            assertTrue(pingFailure.stackTrace.isNotEmpty(), "Transport failure must keep Ping diagnostics")
            val closedCall = assertThrows(ExecutionException::class.java) { controller.ping().get(10, TimeUnit.SECONDS) }.cause
            assertInstanceOf(ConnectionClosedException::class.java, closedCall)
            assertEquals("Connection is closed", closedCall!!.message)
            listOf(outgoing, incoming, pingStream, remotePing, parent, remoteParent).forEach {
                it.closeFuture().get(10, TimeUnit.SECONDS)
            }
            listOf(parent, remoteParent).forEach {
                it.nettyChannel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
                assertFalse(it.nettyChannel.isOpen)
            }
            assertEquals(1, payload.refCnt(), "Reset must release exactly the write-owned reference")
            assertTrue(payload.release(), "The caller's final release must deallocate the payload")
            assertEquals(0, payload.refCnt())
            val fresh =
                client.newStream<PingController>(
                    listOf("/ipfs/ping/1.0.0"),
                    server.peerId,
                    server.listenAddresses().first()
                )
            val freshController = fresh.controller.get(10, TimeUnit.SECONDS)
            val freshStream = fresh.stream.get(10, TimeUnit.SECONDS)
            assertNotSame(parent, freshStream.connection)
            assertTrue(freshController.ping().get(10, TimeUnit.SECONDS) >= 0)
            freshStream.close().get(10, TimeUnit.SECONDS)
        } finally {
            try {
                client.stop().get(10, TimeUnit.SECONDS)
            } finally {
                try {
                    server.stop().get(10, TimeUnit.SECONDS)
                } finally {
                    logger.removeAppender(appender)
                    appender.stop()
                    if (payload.refCnt() > 0) payload.release()
                }
            }
        }
    }
}
