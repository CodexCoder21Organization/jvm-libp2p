package io.libp2p.core

import io.libp2p.core.dsl.host
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.transport.implementation.StreamOverNetty
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelInboundHandlerAdapter
import io.netty.util.ReferenceCountUtil
import io.netty.util.concurrent.DefaultEventExecutorGroup
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class ChildRetirementWhileCallbackHeldTest {
    @Test
    fun yamuxLocalResetDuringCloseCallbackOnEventLoop() {
        checkChildRetirement()
    }
}

class ChildRetirementMatrixTest {
    @Test
    fun yamuxLocalResetDuringReadCallbackOnEventLoop() {
        checkChildRetirement(true, ChildEnding.LOCAL_RESET, false, HeldChildCallback.READ)
    }

    @Test
    fun yamuxLocalResetDuringReadCallbackOnWorker() {
        checkChildRetirement(true, ChildEnding.LOCAL_RESET, true, HeldChildCallback.READ)
    }

    @Test
    fun yamuxLocalResetDuringCloseCallbackOnWorker() {
        checkChildRetirement(true, ChildEnding.LOCAL_RESET, true, HeldChildCallback.INACTIVE)
    }

    @Test
    fun yamuxLocalParentCloseDuringReadCallbackOnEventLoop() {
        checkChildRetirement(true, ChildEnding.LOCAL_PARENT_CLOSE, false, HeldChildCallback.READ)
    }

    @Test
    fun yamuxLocalParentCloseDuringReadCallbackOnWorker() {
        checkChildRetirement(true, ChildEnding.LOCAL_PARENT_CLOSE, true, HeldChildCallback.READ)
    }

    @Test
    fun yamuxLocalParentCloseDuringCloseCallbackOnEventLoop() {
        checkChildRetirement(true, ChildEnding.LOCAL_PARENT_CLOSE, false, HeldChildCallback.INACTIVE)
    }

    @Test
    fun yamuxLocalParentCloseDuringCloseCallbackOnWorker() {
        checkChildRetirement(true, ChildEnding.LOCAL_PARENT_CLOSE, true, HeldChildCallback.INACTIVE)
    }

    @Test
    fun yamuxRemoteResetDuringReadCallbackOnEventLoop() {
        checkChildRetirement(true, ChildEnding.REMOTE_RESET, false, HeldChildCallback.READ)
    }

    @Test
    fun yamuxRemoteResetDuringReadCallbackOnWorker() {
        checkChildRetirement(true, ChildEnding.REMOTE_RESET, true, HeldChildCallback.READ)
    }

    @Test
    fun yamuxRemoteResetDuringCloseCallbackOnEventLoop() {
        checkChildRetirement(true, ChildEnding.REMOTE_RESET, false, HeldChildCallback.INACTIVE)
    }

    @Test
    fun yamuxRemoteResetDuringCloseCallbackOnWorker() {
        checkChildRetirement(true, ChildEnding.REMOTE_RESET, true, HeldChildCallback.INACTIVE)
    }

    @Test
    fun yamuxRemoteParentCloseDuringReadCallbackOnEventLoop() {
        checkChildRetirement(true, ChildEnding.REMOTE_PARENT_CLOSE, false, HeldChildCallback.READ)
    }

    @Test
    fun yamuxRemoteParentCloseDuringReadCallbackOnWorker() {
        checkChildRetirement(true, ChildEnding.REMOTE_PARENT_CLOSE, true, HeldChildCallback.READ)
    }

    @Test
    fun yamuxRemoteParentCloseDuringCloseCallbackOnEventLoop() {
        checkChildRetirement(true, ChildEnding.REMOTE_PARENT_CLOSE, false, HeldChildCallback.INACTIVE)
    }

    @Test
    fun yamuxRemoteParentCloseDuringCloseCallbackOnWorker() {
        checkChildRetirement(true, ChildEnding.REMOTE_PARENT_CLOSE, true, HeldChildCallback.INACTIVE)
    }

    @Test
    fun mplexLocalResetDuringReadCallbackOnEventLoop() {
        checkChildRetirement(false, ChildEnding.LOCAL_RESET, false, HeldChildCallback.READ)
    }

    @Test
    fun mplexLocalResetDuringReadCallbackOnWorker() {
        checkChildRetirement(false, ChildEnding.LOCAL_RESET, true, HeldChildCallback.READ)
    }

    @Test
    fun mplexLocalResetDuringCloseCallbackOnEventLoop() {
        checkChildRetirement(false, ChildEnding.LOCAL_RESET, false, HeldChildCallback.INACTIVE)
    }

    @Test
    fun mplexLocalResetDuringCloseCallbackOnWorker() {
        checkChildRetirement(false, ChildEnding.LOCAL_RESET, true, HeldChildCallback.INACTIVE)
    }

    @Test
    fun mplexLocalParentCloseDuringReadCallbackOnEventLoop() {
        checkChildRetirement(false, ChildEnding.LOCAL_PARENT_CLOSE, false, HeldChildCallback.READ)
    }

    @Test
    fun mplexLocalParentCloseDuringReadCallbackOnWorker() {
        checkChildRetirement(false, ChildEnding.LOCAL_PARENT_CLOSE, true, HeldChildCallback.READ)
    }

    @Test
    fun mplexLocalParentCloseDuringCloseCallbackOnEventLoop() {
        checkChildRetirement(false, ChildEnding.LOCAL_PARENT_CLOSE, false, HeldChildCallback.INACTIVE)
    }

    @Test
    fun mplexLocalParentCloseDuringCloseCallbackOnWorker() {
        checkChildRetirement(false, ChildEnding.LOCAL_PARENT_CLOSE, true, HeldChildCallback.INACTIVE)
    }

    @Test
    fun mplexRemoteResetDuringReadCallbackOnEventLoop() {
        checkChildRetirement(false, ChildEnding.REMOTE_RESET, false, HeldChildCallback.READ)
    }

    @Test
    fun mplexRemoteResetDuringReadCallbackOnWorker() {
        checkChildRetirement(false, ChildEnding.REMOTE_RESET, true, HeldChildCallback.READ)
    }

    @Test
    fun mplexRemoteResetDuringCloseCallbackOnEventLoop() {
        checkChildRetirement(false, ChildEnding.REMOTE_RESET, false, HeldChildCallback.INACTIVE)
    }

    @Test
    fun mplexRemoteResetDuringCloseCallbackOnWorker() {
        checkChildRetirement(false, ChildEnding.REMOTE_RESET, true, HeldChildCallback.INACTIVE)
    }

    @Test
    fun mplexRemoteParentCloseDuringReadCallbackOnEventLoop() {
        checkChildRetirement(false, ChildEnding.REMOTE_PARENT_CLOSE, false, HeldChildCallback.READ)
    }

    @Test
    fun mplexRemoteParentCloseDuringReadCallbackOnWorker() {
        checkChildRetirement(false, ChildEnding.REMOTE_PARENT_CLOSE, true, HeldChildCallback.READ)
    }

    @Test
    fun mplexRemoteParentCloseDuringCloseCallbackOnEventLoop() {
        checkChildRetirement(false, ChildEnding.REMOTE_PARENT_CLOSE, false, HeldChildCallback.INACTIVE)
    }

    @Test
    fun mplexRemoteParentCloseDuringCloseCallbackOnWorker() {
        checkChildRetirement(false, ChildEnding.REMOTE_PARENT_CLOSE, true, HeldChildCallback.INACTIVE)
    }
}

private enum class ChildEnding { LOCAL_RESET, LOCAL_PARENT_CLOSE, REMOTE_RESET, REMOTE_PARENT_CLOSE }
private enum class HeldChildCallback { READ, INACTIVE }

@Suppress("DEPRECATION")
private fun checkChildRetirement(
    yamux: Boolean = true,
    ending: ChildEnding = ChildEnding.LOCAL_RESET,
    separateExecutor: Boolean = false,
    callback: HeldChildCallback = HeldChildCallback.INACTIVE
) {
    val accepted = CompletableFuture<Stream>()
    val binding = object : StrictProtocolBinding<Stream>(
        "/child-retirement/1.0.0",
        object : P2PChannelHandler<Stream> {
            override fun initChannel(ch: P2PChannel): CompletableFuture<Stream> {
                val stream = ch as Stream
                if (!stream.isInitiator) accepted.complete(stream)
                return CompletableFuture.completedFuture(stream)
            }
        }
    ) {}
    val makeHost = {
        host {
            muxers { +(if (yamux) StreamMuxerProtocol.getYamux() else StreamMuxerProtocol.Mplex) }
            protocols { +binding }
            network { listen("/ip4/127.0.0.1/tcp/0") }
        }
    }
    val client = makeHost()
    val server = makeHost()
    val release = CountDownLatch(1)
    val executor = if (separateExecutor) DefaultEventExecutorGroup(1) else null
    try {
        client.start().get(10, TimeUnit.SECONDS)
        server.start().get(10, TimeUnit.SECONDS)
        val outgoing = client.newStream<Stream>(
            listOf("/child-retirement/1.0.0"), server.peerId, *server.listenAddresses().toTypedArray()
        ).controller.get(10, TimeUnit.SECONDS)
        val incoming = accepted.get(10, TimeUnit.SECONDS)
        val channel = (incoming as StreamOverNetty).nettyChannel
        val childClosed = incoming.closeFuture()
        val parentClosed = incoming.connection.closeFuture()
        val peerClosed = outgoing.connection.closeFuture()
        val ready = CompletableFuture<Unit>()
        val entered = CompletableFuture<Boolean>()
        val removed = CompletableFuture<Unit>()
        val closingStarted = CompletableFuture<Unit>()
        val callbackReturned = AtomicBoolean()
        val readCount = AtomicInteger()
        val inactiveCount = AtomicInteger()
        val unregisteredCount = AtomicInteger()
        val removedCount = AtomicInteger()
        // This application observer stays on the channel loop, before the optional worker handler.
        incoming.pushHandler(object : ChannelInboundHandlerAdapter() {
            override fun channelInactive(ctx: ChannelHandlerContext) {
                closingStarted.complete(Unit)
                ctx.fireChannelInactive()
            }
        })
        val hold = { ctx: ChannelHandlerContext ->
            entered.complete(ctx.channel().eventLoop().inEventLoop())
            try {
                check(release.await(10, TimeUnit.SECONDS)) { "Test did not release the application callback" }
            } finally {
                callbackReturned.set(true)
            }
        }
        val handler = object : ChannelInboundHandlerAdapter() {
            override fun handlerAdded(ctx: ChannelHandlerContext) {
                ready.complete(Unit)
            }

            override fun channelRead(ctx: ChannelHandlerContext, msg: Any) {
                try {
                    assertEquals(1, (msg as ByteBuf).readableBytes(), "The application receives one request byte")
                    assertEquals(7, msg.readUnsignedByte().toInt(), "The request byte must be preserved")
                    readCount.incrementAndGet()
                    if (callback == HeldChildCallback.READ) hold(ctx)
                } finally {
                    ReferenceCountUtil.release(msg)
                }
            }

            override fun channelInactive(ctx: ChannelHandlerContext) {
                inactiveCount.incrementAndGet()
                if (callback == HeldChildCallback.INACTIVE) hold(ctx)
                ctx.fireChannelInactive()
            }

            override fun channelUnregistered(ctx: ChannelHandlerContext) {
                unregisteredCount.incrementAndGet()
                ctx.fireChannelUnregistered()
            }

            override fun handlerRemoved(ctx: ChannelHandlerContext) {
                removedCount.incrementAndGet()
                removed.complete(Unit)
            }
        }
        if (executor == null) incoming.pushHandler(handler) else channel.pipeline().addLast(executor, "held-application", handler)
        ready.get(10, TimeUnit.SECONDS)
        assertTrue(server.streams.any { it === incoming }, "The exact child must be listed before closing")
        if (callback == HeldChildCallback.READ) {
            outgoing.writeAndFlushWithFuture(Unpooled.wrappedBuffer(byteArrayOf(7))).get(10, TimeUnit.SECONDS)
            assertEquals(!separateExecutor, entered.get(10, TimeUnit.SECONDS), "The callback must use the requested executor")
        }
        val operation = when (ending) {
            ChildEnding.LOCAL_RESET -> incoming.reset()
            ChildEnding.LOCAL_PARENT_CLOSE -> incoming.connection.close()
            ChildEnding.REMOTE_RESET -> outgoing.reset()
            ChildEnding.REMOTE_PARENT_CLOSE -> outgoing.connection.close()
        }
        // Reaching here proves that the public call itself returned while the latch stays held.
        if (ending == ChildEnding.REMOTE_RESET || ending == ChildEnding.REMOTE_PARENT_CLOSE) {
            operation.get(10, TimeUnit.SECONDS)
        }
        if (callback == HeldChildCallback.INACTIVE) {
            assertEquals(!separateExecutor, entered.get(10, TimeUnit.SECONDS), "The callback must use the requested executor")
        }
        if (separateExecutor) {
            // Receipt of remote closure is observed on the receiving child, not inferred from a write.
            closingStarted.get(10, TimeUnit.SECONDS)
            channel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
        }
        assertEquals(1L, release.count, "The callback must still be held at the observation point")
        assertFalse(callbackReturned.get(), "The callback must still be held at the observation point")
        val operationDone = operation.isDone
        val childDone = childClosed.isDone
        val childListed = server.streams.any { it === incoming }
        val parentDone = parentClosed.isDone
        val label = "${if (yamux) "yamux" else "mplex"}/$ending/$callback/${if (separateExecutor) "worker" else "event-loop"}"
        println("HELD $label callReturned=true operation=$operationDone child=$childDone listed=$childListed parent=$parentDone")
        release.countDown()
        operation.get(10, TimeUnit.SECONDS)
        childClosed.get(10, TimeUnit.SECONDS)
        outgoing.closeFuture().get(10, TimeUnit.SECONDS)
        removed.get(10, TimeUnit.SECONDS)
        channel.eventLoop().submit {}.get(10, TimeUnit.SECONDS)
        val parentEnding = ending == ChildEnding.LOCAL_PARENT_CLOSE || ending == ChildEnding.REMOTE_PARENT_CLOSE
        if (parentEnding) {
            parentClosed.get(10, TimeUnit.SECONDS)
            peerClosed.get(10, TimeUnit.SECONDS)
        }
        println("RELEASED $label operation=true child=true listed=${server.streams.any { it === incoming }} read=${readCount.get()} inactive=${inactiveCount.get()} unregistered=${unregisteredCount.get()} removed=${removedCount.get()}")
        assertAll(
            { assertTrue(callbackReturned.get(), "The held callback must return after release") },
            { assertEquals(if (callback == HeldChildCallback.READ) 1 else 0, readCount.get(), "The read callback must be delivered exactly once when requested") },
            { assertEquals(1, inactiveCount.get(), "The inactive callback must be delivered exactly once") },
            { assertEquals(1, unregisteredCount.get(), "The unregistered callback must be delivered exactly once") },
            { assertEquals(1, removedCount.get(), "The removed callback must be delivered exactly once") },
            { assertFalse(server.streams.any { it === incoming }, "The child must leave the public stream list after release") },
            {
                if (parentEnding) {
                    assertTrue(parentDone, "The parent close future must complete while the application callback is held")
                } else {
                    assertFalse(parentDone, "Resetting one child must leave its parent live")
                }
            },
            { assertTrue(operationDone, "The ending operation must complete while the application callback is held") },
            { assertTrue(childDone, "The child close future must complete while the application callback is held") },
            { assertFalse(childListed, "The child must leave the public stream list while the application callback is held") }
        )
    } finally {
        release.countDown()
        try {
            try {
                client.stop().get(10, TimeUnit.SECONDS)
            } finally {
                server.stop().get(10, TimeUnit.SECONDS)
            }
        } finally {
            executor?.shutdownGracefully(0, 10, TimeUnit.SECONDS)?.get(10, TimeUnit.SECONDS)
        }
    }
}
