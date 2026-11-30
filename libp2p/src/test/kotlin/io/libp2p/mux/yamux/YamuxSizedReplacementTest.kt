package io.libp2p.mux.yamux

import io.libp2p.core.PeerId
import io.libp2p.core.StreamHandler
import io.libp2p.core.multistream.MultistreamProtocolV1
import io.libp2p.core.security.SecureChannel
import io.libp2p.crypto.keys.unmarshalEd25519PrivateKey
import io.libp2p.etc.CONNECTION
import io.libp2p.tools.TestChannel
import io.libp2p.transport.implementation.ConnectionOverNetty
import io.libp2p.transport.implementation.StreamOverNetty
import io.netty.buffer.ByteBuf
import io.netty.buffer.ByteBufUtil
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelOutboundHandlerAdapter
import io.netty.channel.ChannelPromise
import io.netty.util.ReferenceCountUtil
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class YamuxSizedReplacementTest {
    @ParameterizedTest
    @CsvSource("32,64", "128,64", "128,0")
    fun `final replacement size determines queue frame and returned budget`(originalSize: Int, replacementSize: Int) {
        val frames = SizedReplacementFrames()
        val handler = sizedReplacementMux()
        val channel = sizedReplacementChannel("sized-replacement", frames, handler)
        AutoCloseable { channel.finishAndReleaseAll() }.use {
            val stream = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val sibling = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val replacements = mutableListOf<ByteBuf>()
            stream.nettyChannel.pipeline().addFirst(object : ChannelOutboundHandlerAdapter() {
                override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                    val original = msg as ByteBuf
                    val next = Unpooled.buffer(maxOf(1, replacementSize)).writeZero(replacementSize)
                    replacements += next
                    original.release()
                    ctx.write(next, promise)
                }
            })
            val original = Unpooled.buffer(originalSize).writeZero(originalSize)
            var completions = 0
            var releasedAtCompletion: List<Int>? = null
            var callbackProbePending: Boolean? = null
            var callbackProbeCancelled: Boolean? = null
            var callbackData: ByteBuf? = null
            val caller = stream.nettyChannel.newPromise().also {
                it.addListener {
                    completions++
                    releasedAtCompletion = replacements.map { replacement -> replacement.refCnt() }
                    val data = Unpooled.buffer(128).writeZero(128)
                    callbackData = data
                    val probe = sibling.nettyChannel.write(data)
                    callbackProbePending = !probe.isDone
                    callbackProbeCancelled = probe.cancel(false)
                    sibling.nettyChannel.flush()
                }
            }
            // The empty replacement remains queued while its sibling uses the entire frame budget.
            stream.nettyChannel.write(original, caller)
            if (replacementSize > 0) stream.nettyChannel.flush()
            channel.runPendingTasks()
            assertThat(original.refCnt()).isZero()
            assertThat(caller.isDone).describedAs("A fitting replacement must remain accepted: %s", caller).isFalse()
            if (replacementSize == 0) {
                val boundary = sibling.writeAndFlushWithFuture(Unpooled.buffer(116).writeZero(116))
                channel.runPendingTasks()
                assertThat(boundary.isDone).describedAs("An empty queued replacement consumes no payload budget: %s", boundary).isFalse()
                assertThat(frames.held).hasSize(1)
                frames.completeNext()
                channel.runPendingTasks()
                assertThat(boundary).isCompletedWithValue(Unit)
                stream.nettyChannel.flush()
            } else {
                assertThat(frames.held).hasSize(1)
                assertThat(frames.held.single().first.length).isEqualTo(replacementSize.toLong())
                assertThat(ByteBufUtil.getBytes(frames.held.single().first.data!!)).containsExactly(*ByteArray(replacementSize))
                frames.completeNext()
            }
            channel.runPendingTasks()
            assertThat(caller.isSuccess).isTrue()
            assertThat(completions).isEqualTo(1)
            assertThat(releasedAtCompletion).containsExactly(0)
            assertThat(callbackProbePending).isTrue()
            assertThat(callbackProbeCancelled).isTrue()
            assertThat(callbackData).isNotNull()
            assertThat(checkNotNull(callbackData).refCnt()).isZero()
            assertThat(replacements).hasSize(1).allMatch { it.refCnt() == 0 }
            assertThat(channel.isOpen).isTrue()
            // Exact payload admission proves no reservation survives completion.
            val budget = Unpooled.buffer(128).writeZero(128)
            val probe = sibling.nettyChannel.write(budget)
            channel.runPendingTasks()
            assertThat(probe.isDone).isFalse()
            assertThat(probe.cancel(false)).isTrue()
            sibling.nettyChannel.flush()
            channel.runPendingTasks()
            assertThat(budget.refCnt()).isZero()
            assertThat(frames.held).isEmpty()
            assertThat(completions).isEqualTo(1)
        }
    }

    @ParameterizedTest
    @CsvSource("32,64", "128,64", "128,0")
    fun `unflushed admission charges the final payload and rejects one byte beyond it`(originalSize: Int, replacementSize: Int) {
        val frames = SizedReplacementFrames()
        val handler = sizedReplacementMux()
        val channel = sizedReplacementChannel("sized-queue-boundary", frames, handler)
        AutoCloseable { channel.finishAndReleaseAll() }.use {
            val stream = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val sibling = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val overflow = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val overflowId = frames.opened.last()
            val replacements = mutableListOf<ByteBuf>()
            stream.nettyChannel.pipeline().addFirst(object : ChannelOutboundHandlerAdapter() {
                override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                    val original = msg as ByteBuf
                    val next = Unpooled.buffer(maxOf(1, replacementSize)).writeZero(replacementSize)
                    replacements += next
                    original.release()
                    ctx.write(next, promise)
                }
            })
            val original = Unpooled.buffer(originalSize).writeZero(originalSize)
            val first = stream.nettyChannel.write(original)
            val remaining = Unpooled.buffer(128 - replacementSize).writeZero(128 - replacementSize)
            val second = sibling.nettyChannel.write(remaining)
            channel.runPendingTasks()
            assertThat(first.isDone).isFalse()
            assertThat(second.isDone).describedAs("Final payloads totaling exactly 128 bytes must be admitted").isFalse()
            val expectedBudgetFailure =
                "Yamux parent outbound buffer exceeded configured budget; " +
                    "peer=${(channel.attr(CONNECTION).get() as ConnectionOverNetty).secureSession().remoteId}, " +
                    "pendingBytes=0, attemptedFrameBytes=12, projectedPendingBytes=140, " +
                    "budgetBytes=128, overBudgetDurationMillis=0, channel=$channel. Closing stalled connection."
            val extra = Unpooled.buffer(1).writeByte(1)
            val rejected = overflow.nettyChannel.write(extra)
            channel.runPendingTasks()
            assertThat(rejected.isDone).isTrue()
            assertThat(rejected.cause())
                .isInstanceOf(io.libp2p.mux.WriteBufferOverflowMuxerException::class.java)
                .hasMessage(
                    "Yamux queued write exceeds connection limit; stream=$overflowId, " +
                        "queuedBytes=128, attemptedWriteBytes=1, projectedBytes=129, limitBytes=128. Resetting stream."
                )
            assertThat(extra.refCnt()).isZero()
            assertThatThrownBy { channel.checkException() }
                .isInstanceOf(io.libp2p.mux.YamuxOutboundBufferExceededException::class.java)
                .hasMessage(expectedBudgetFailure)
            assertThat(channel.isOpen).isFalse()
            // The reset frame may close a connection whose entire payload budget is queued.
            channel.close().get(5, TimeUnit.SECONDS)
            channel.runPendingTasks()
            assertThat(first.isDone).isTrue()
            assertThat(first.isSuccess).isFalse()
            assertThat(second.isDone).isTrue()
            assertThat(second.isSuccess).isFalse()
            assertThat(original.refCnt()).isZero()
            assertThat(remaining.refCnt()).isZero()
            assertThat(replacements).hasSize(1).allMatch { it.refCnt() == 0 }
            assertThat(frames.held).isEmpty()
        }
    }

    @Test
    fun `grown replacement rejected at admission releases both buffers once`() {
        val frames = SizedReplacementFrames()
        val handler = sizedReplacementMux()
        val channel = sizedReplacementChannel("grown-admission-overflow", frames, handler)
        AutoCloseable { channel.finishAndReleaseAll() }.use {
            val stream = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val streamId = frames.opened.last()
            val sibling = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val replacements = mutableListOf<ByteBuf>()
            stream.nettyChannel.pipeline().addFirst(object : ChannelOutboundHandlerAdapter() {
                override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                    val original = msg as ByteBuf
                    val next = Unpooled.buffer(65).writeZero(65)
                    replacements += next
                    original.release()
                    ctx.write(next, promise)
                }
            })
            val queuedData = Unpooled.buffer(64).writeZero(64)
            val queued = sibling.nettyChannel.write(queuedData)
            var completions = 0
            val caller = stream.nettyChannel.newPromise().also { it.addListener { completions++ } }
            val original = Unpooled.buffer(32).writeZero(32)
            stream.nettyChannel.write(original, caller)
            channel.runPendingTasks()
            assertThat(caller.isDone).describedAs("64 queued + 65 substituted bytes must fail before flush").isTrue()
            assertThat(caller.cause())
                .isInstanceOf(io.libp2p.mux.WriteBufferOverflowMuxerException::class.java)
                .hasMessage(
                    "Yamux queued write exceeds connection limit; stream=$streamId, " +
                        "queuedBytes=64, attemptedWriteBytes=65, projectedBytes=129, limitBytes=128. Resetting stream."
                )
            assertThat(completions).isEqualTo(1)
            assertThat(original.refCnt()).isZero()
            assertThat(replacements).hasSize(1).allMatch { it.refCnt() == 0 }
            assertThat(stream.nettyChannel.isOpen).isFalse()
            assertThat(channel.isOpen).isTrue()
            assertThat(queued.isDone).isFalse()
            assertThat(queued.cancel(false)).isTrue()
            sibling.nettyChannel.flush()
            channel.runPendingTasks()
            assertThat(queuedData.refCnt()).isZero()
            val data = Unpooled.buffer(116).writeZero(116)
            val next = sibling.writeAndFlushWithFuture(data)
            channel.runPendingTasks()
            assertThat(next.isDone).isFalse()
            assertThat(frames.held).hasSize(1)
            frames.completeNext()
            channel.runPendingTasks()
            assertThat(next).isCompletedWithValue(Unit)
            assertThat(data.refCnt()).isZero()
            assertThat(completions).isEqualTo(1)
        }
    }

    @Test
    fun `failed child entry creation leaves the connection budget available`() {
        val frames = SizedReplacementFrames()
        val handler = sizedReplacementMux()
        val channel = sizedReplacementChannel("failed-entry-creation", frames, handler)
        AutoCloseable { channel.finishAndReleaseAll() }.use {
            val stream = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val sibling = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val released = Unpooled.buffer(1).writeByte(1)
            assertThat(released.release()).isTrue()
            var completions = 0
            val caller = stream.nettyChannel.newPromise().also { it.addListener { completions++ } }
            stream.nettyChannel.write(released, caller)
            channel.runPendingTasks()
            assertThat(caller.isDone).isTrue()
            assertThat(caller.cause()).isInstanceOf(io.netty.util.IllegalReferenceCountException::class.java)
                .hasMessage("refCnt: 0, decrement: 1")
            assertThat(completions).isEqualTo(1)
            assertThat(released.refCnt()).isZero()
            assertThat(channel.isOpen).isTrue()
            val budget = Unpooled.buffer(128).writeZero(128)
            val probe = sibling.nettyChannel.write(budget)
            channel.runPendingTasks()
            assertThat(probe.isDone).describedAs("A rejected entry must not retain a reservation").isFalse()
            assertThat(probe.cancel(false)).isTrue()
            sibling.nettyChannel.flush()
            channel.runPendingTasks()
            assertThat(budget.refCnt()).isZero()
            val next = sibling.writeAndFlushWithFuture(Unpooled.buffer(116).writeZero(116))
            channel.runPendingTasks()
            assertThat(next.isDone).isFalse()
            assertThat(frames.held).hasSize(1)
            frames.completeNext()
            channel.runPendingTasks()
            assertThat(next).isCompletedWithValue(Unit)
            assertThat(completions).isEqualTo(1)
        }
    }

    @Test
    fun `grown replacement waits for actual payload window credit`() {
        val frames = SizedReplacementFrames()
        val handler = YamuxHandler(
            MultistreamProtocolV1,
            256,
            null,
            StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) },
            true,
            128,
            DEFAULT_ACK_BACKLOG_LIMIT,
            64
        )
        val channel = sizedReplacementChannel("grown-window-replacement", frames, handler)
        AutoCloseable { channel.finishAndReleaseAll() }.use {
            val stream = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val sibling = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS)
            val payload = ByteArray(96) { it.toByte() }
            val replacements = mutableListOf<ByteBuf>()
            stream.nettyChannel.pipeline().addFirst(object : ChannelOutboundHandlerAdapter() {
                override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                    val original = msg as ByteBuf
                    val next = Unpooled.wrappedBuffer(payload)
                    replacements += next
                    original.release()
                    ctx.write(next, promise)
                }
            })
            val original = Unpooled.buffer(32).writeZero(32)
            var completions = 0
            val caller = stream.nettyChannel.newPromise().also { it.addListener { completions++ } }
            stream.nettyChannel.writeAndFlush(original, caller)
            channel.runPendingTasks()
            assertThat(caller.isDone).isFalse()
            assertThat(frames.held).hasSize(1)
            val id = frames.held.single().first.id
            assertThat(ByteBufUtil.getBytes(frames.held.single().first.data!!)).containsExactly(*payload.copyOfRange(0, 64))
            frames.completeNext()
            channel.runPendingTasks()
            assertThat(caller.isDone).describedAs("The replacement's last 32 bytes still need window credit").isFalse()
            val siblingWrite = sibling.writeAndFlushWithFuture(Unpooled.buffer(32).writeZero(32))
            channel.runPendingTasks()
            assertThat(siblingWrite.isDone).isFalse()
            assertThat(frames.held).hasSize(1)
            frames.completeNext()
            channel.runPendingTasks()
            assertThat(siblingWrite).isCompletedWithValue(Unit)
            assertThat(caller.isDone).isFalse()
            channel.writeInbound(YamuxFrame(id, YamuxType.WINDOW_UPDATE, YamuxFlag.NONE, 32))
            channel.runPendingTasks()
            assertThat(frames.held).hasSize(1)
            assertThat(ByteBufUtil.getBytes(frames.held.single().first.data!!)).containsExactly(*payload.copyOfRange(64, 96))
            assertThat(caller.isDone).isFalse()
            frames.completeNext()
            channel.runPendingTasks()
            assertThat(caller.isSuccess).isTrue()
            assertThat(completions).isEqualTo(1)
            assertThat(original.refCnt()).isZero()
            assertThat(replacements).hasSize(1).allMatch { it.refCnt() == 0 }
            assertThat(channel.isOpen).isTrue()
        }
    }

    @Test
    fun `entry reservation and active exclusion use the same admitted size`() {
        val frames = SizedReplacementFrames()
        val handler = YamuxHandler(
            MultistreamProtocolV1,
            256,
            null,
            StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) },
            true,
            64,
            DEFAULT_ACK_BACKLOG_LIMIT,
            1024
        )
        val channel = sizedReplacementChannel("admitted-size", frames, handler)
        AutoCloseable { channel.finishAndReleaseAll() }.use {
            val stream = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val sibling = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val replacements = mutableListOf<ByteBuf>()
            stream.nettyChannel.pipeline().addFirst(object : ChannelOutboundHandlerAdapter() {
                var retained: ByteBuf? = null
                override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                    val previous = msg as ByteBuf
                    val next = Unpooled.wrappedBuffer(ByteArray(64) { it.toByte() })
                    replacements += next
                    retained = next.retain()
                    previous.release()
                    ctx.write(next, promise)
                }
                override fun flush(ctx: ChannelHandlerContext) {
                    val next = retained
                    retained = null
                    if (next == null) {
                        ctx.flush()
                    } else {
                        next.readerIndex(32)
                        try {
                            ctx.flush()
                        } finally {
                            next.release()
                        }
                    }
                }
                override fun handlerRemoved(ctx: ChannelHandlerContext) {
                    retained?.release()
                    retained = null
                }
            })
            val original = Unpooled.buffer(32).writeZero(32)
            var completions = 0
            val caller = stream.nettyChannel.newPromise().also { it.addListener { completions++ } }
            stream.nettyChannel.write(original, caller)
            channel.runPendingTasks()
            assertThat(caller.isDone).isFalse()
            stream.nettyChannel.flush()
            channel.runPendingTasks()
            assertThat(caller.isDone).describedAs("Active exclusion must match the admitted entry size of 64 bytes").isFalse()
            assertThat(frames.held).hasSize(1)
            assertThat(ByteBufUtil.getBytes(frames.held.single().first.data!!))
                .containsExactly(*ByteArray(32) { (it + 32).toByte() })
            frames.completeNext()
            channel.runPendingTasks()
            assertThat(caller.isSuccess).isTrue()
            assertThat(completions).isEqualTo(1)
            assertThat(original.refCnt()).isZero()
            assertThat(replacements).hasSize(1).allMatch { it.refCnt() == 0 }
            val data = Unpooled.buffer(64).writeZero(64)
            val next = sibling.nettyChannel.write(data)
            channel.runPendingTasks()
            assertThat(next.isDone).isFalse()
            assertThat(next.cancel(false)).isTrue()
            sibling.nettyChannel.flush()
            channel.runPendingTasks()
            assertThat(data.refCnt()).isZero()
            assertThat(channel.isOpen).isTrue()
        }
    }

    @ParameterizedTest
    @ValueSource(strings = ["child", "parent"])
    fun `unflushed substituted entry releases on close`(close: String) {
        val frames = SizedReplacementFrames()
        val handler = sizedReplacementMux()
        val channel = sizedReplacementChannel("unflushed-substitution-close", frames, handler)
        AutoCloseable { channel.finishAndReleaseAll() }.use {
            val stream = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val sibling = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val replacements = mutableListOf<ByteBuf>()
            stream.nettyChannel.pipeline().addFirst(object : ChannelOutboundHandlerAdapter() {
                override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                    val original = msg as ByteBuf
                    val next = original.copy()
                    replacements += next
                    original.release()
                    ctx.write(next, promise)
                }
            })
            val original = Unpooled.buffer(64).writeZero(64)
            var completions = 0
            val caller = stream.nettyChannel.newPromise().also { it.addListener { completions++ } }
            stream.nettyChannel.write(original, caller)
            channel.runPendingTasks()
            assertThat(caller.isDone).isFalse()
            assertThat(original.refCnt()).isZero()
            assertThat(replacements).hasSize(1)
            assertThat(replacements.single().refCnt()).isPositive()
            assertThat(frames.held).isEmpty()
            if (close == "child") stream.close().get(5, TimeUnit.SECONDS) else channel.close().get(5, TimeUnit.SECONDS)
            channel.runPendingTasks()
            assertThat(caller.isDone).isTrue()
            assertThat(caller.isSuccess).isFalse()
            assertThat(completions).isEqualTo(1)
            assertThat(original.refCnt()).isZero()
            assertThat(replacements.single().refCnt()).isZero()
            stream.close().get(5, TimeUnit.SECONDS)
            if (close == "child") {
                assertThat(channel.isOpen).isTrue()
                val budget = Unpooled.buffer(128).writeZero(128)
                val probe = sibling.nettyChannel.write(budget)
                channel.runPendingTasks()
                assertThat(probe.isDone).describedAs("Child close returns the entire budget").isFalse()
                assertThat(probe.cancel(false)).isTrue()
                sibling.nettyChannel.flush()
                channel.runPendingTasks()
                assertThat(budget.refCnt()).isZero()
                val data = Unpooled.buffer(116).writeZero(116)
                val next = sibling.writeAndFlushWithFuture(data)
                channel.runPendingTasks()
                assertThat(next.isDone).isFalse()
                assertThat(frames.held).hasSize(1)
                assertThat(ByteBufUtil.getBytes(frames.held.single().first.data!!)).containsExactly(*ByteArray(116))
                frames.completeNext()
                channel.runPendingTasks()
                assertThat(next).isCompletedWithValue(Unit)
                assertThat(data.refCnt()).isZero()
            } else {
                assertThat(channel.isOpen).isFalse()
                assertThat(stream.nettyChannel.isOpen).isFalse()
                val targetData = Unpooled.buffer(128).writeZero(128)
                val targetRejected = stream.nettyChannel.writeAndFlush(targetData)
                channel.runPendingTasks()
                assertThat(targetRejected.isDone).isTrue()
                assertThat(targetRejected.isSuccess).isFalse()
                assertThat(targetData.refCnt()).isZero()
                assertThat(sibling.nettyChannel.isOpen).isFalse()
                val data = Unpooled.buffer(128).writeZero(128)
                val rejected = sibling.nettyChannel.writeAndFlush(data)
                channel.runPendingTasks()
                assertThat(rejected.isDone).isTrue()
                assertThat(rejected.isSuccess).isFalse()
                assertThat(data.refCnt()).isZero()
            }
            assertThat(completions).isEqualTo(1)
            assertThat(frames.held).isEmpty()
        }
    }

    @ParameterizedTest
    @ValueSource(strings = ["success", "failure", "cancellation"])
    fun `copy slice composite replacement chain releases every reference`(outcome: String) {
        val frames = SizedReplacementFrames()
        val handler = sizedReplacementMux()
        val channel = sizedReplacementChannel("replacement-chain", frames, handler)
        AutoCloseable { channel.finishAndReleaseAll() }.use {
            val stream = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val sibling = handler.createStream(StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) })
                .also { channel.runPendingTasks() }.stream.get(5, TimeUnit.SECONDS) as StreamOverNetty
            val replacements = mutableListOf<ByteBuf>()
            // addFirst reverses pipeline insertion; outbound traversal visits copy, slice, composite.
            for (kind in listOf("copy", "slice", "composite")) {
                stream.nettyChannel.pipeline().addFirst(object : ChannelOutboundHandlerAdapter() {
                    override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
                        val previous = msg as ByteBuf
                        val next = when (kind) {
                            "copy" -> previous.copy()
                            "slice" -> previous.retainedSlice()
                            else -> Unpooled.compositeBuffer(2).addComponents(
                                true,
                                previous.retainedSlice(0, 32),
                                previous.retainedSlice(32, 32)
                            )
                        }
                        replacements += next
                        previous.release()
                        ctx.write(next, promise)
                    }
                })
            }
            val expected = ByteArray(64) { it.toByte() }
            val original = Unpooled.wrappedBuffer(expected)
            var completions = 0
            val caller = stream.nettyChannel.newPromise().also { it.addListener { completions++ } }
            stream.nettyChannel.write(original, caller)
            channel.runPendingTasks()
            assertThat(replacements).hasSize(3)
            assertThat(original.refCnt()).isZero()
            assertThat(caller.isDone).isFalse()
            val failure = java.io.IOException("replacement chain parent write failed")
            if (outcome == "cancellation") {
                assertThat(caller.cancel(false)).isTrue()
            }
            stream.nettyChannel.flush()
            channel.runPendingTasks()
            if (outcome == "cancellation") {
                assertThat(frames.held).isEmpty()
                assertThat(caller.isCancelled).isTrue()
            } else {
                assertThat(frames.held).hasSize(1)
                assertThat(ByteBufUtil.getBytes(frames.held.single().first.data!!)).containsExactly(*expected)
                assertThat(caller.isDone).isFalse()
                if (outcome == "success") frames.completeNext() else frames.failNext(failure)
                channel.runPendingTasks()
                if (outcome == "success") assertThat(caller.isSuccess).isTrue() else assertThat(caller.cause()).isSameAs(failure)
            }
            assertThat(caller.isDone).isTrue()
            assertThat(completions).isEqualTo(1)
            assertThat(replacements).allMatch { it.refCnt() == 0 }
            assertThat(original.refCnt()).isZero()
            assertThat(channel.isOpen).isTrue()
            val budget = Unpooled.buffer(128).writeZero(128)
            val probe = sibling.nettyChannel.write(budget)
            channel.runPendingTasks()
            assertThat(probe.isDone).isFalse()
            assertThat(probe.cancel(false)).isTrue()
            sibling.nettyChannel.flush()
            channel.runPendingTasks()
            assertThat(budget.refCnt()).isZero()
            val next = sibling.writeAndFlushWithFuture(Unpooled.buffer(116).writeZero(116))
            channel.runPendingTasks()
            assertThat(next.isDone).isFalse()
            assertThat(frames.held).hasSize(1)
            frames.completeNext()
            channel.runPendingTasks()
            assertThat(next).isCompletedWithValue(Unit)
            assertThat(completions).isEqualTo(1)
        }
    }
}

private fun sizedReplacementChannel(name: String, frames: SizedReplacementFrames, handler: YamuxHandler): TestChannel {
    val channel = TestChannel(name, true, frames, handler)
    val localKey = unmarshalEd25519PrivateKey(ByteArray(32) { 1 }).publicKey()
    val remoteKey = unmarshalEd25519PrivateKey(ByteArray(32) { 2 }).publicKey()
    (channel.attr(CONNECTION).get() as ConnectionOverNetty).setSecureSession(
        SecureChannel.Session(PeerId.fromPubKey(localKey), PeerId.fromPubKey(remoteKey), remoteKey, null)
    )
    return channel
}

private fun sizedReplacementMux() = YamuxHandler(
    MultistreamProtocolV1,
    256,
    null,
    StreamHandler<Unit> { CompletableFuture.completedFuture(Unit) },
    true,
    128,
    DEFAULT_ACK_BACKLOG_LIMIT,
    1024
)

private class SizedReplacementFrames : ChannelOutboundHandlerAdapter() {
    val held = ArrayDeque<Pair<YamuxFrame, ChannelPromise>>()
    val opened = mutableListOf<io.libp2p.etc.util.netty.mux.MuxId>()

    override fun write(ctx: ChannelHandlerContext, msg: Any, promise: ChannelPromise) {
        if (msg is YamuxFrame && msg.data?.isReadable == true) {
            held.addLast(msg to promise)
        } else {
            if (msg is YamuxFrame && YamuxFlag.SYN in msg.flags) opened += msg.id
            ReferenceCountUtil.release(msg)
            promise.setSuccess()
        }
    }

    fun failNext(cause: Throwable) {
        val (frame, promise) = held.removeFirst()
        ReferenceCountUtil.release(frame)
        promise.setFailure(cause)
    }

    fun completeNext() {
        val (frame, promise) = held.removeFirst()
        ReferenceCountUtil.release(frame)
        promise.setSuccess()
    }

    override fun close(ctx: ChannelHandlerContext, promise: ChannelPromise) {
        while (held.isNotEmpty()) {
            val (frame, pending) = held.removeFirst()
            ReferenceCountUtil.release(frame)
            pending.tryFailure(io.libp2p.core.ConnectionClosedException("Parent closed with a held replacement frame"))
        }
        ctx.close(promise)
    }
}
