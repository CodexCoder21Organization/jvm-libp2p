package io.libp2p.network

import io.libp2p.core.*
import io.libp2p.core.dsl.host
import io.libp2p.core.multistream.StrictProtocolBinding
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.etc.types.forward
import io.libp2p.protocol.ProtocolHandler
import io.libp2p.security.noise.NoiseXXSecureChannel
import io.libp2p.transport.implementation.ConnectionOverNetty
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.TimeoutException

class NetworkProvisionalStreamOutcomeTest {
    @ParameterizedTest
    @CsvSource(
        "false,success", "true,success",
        "false,early-cancel", "true,early-cancel",
        "false,negotiation-failure", "true,negotiation-failure",
        "false,released-hold", "true,released-hold",
        "false,queued-cancel", "true,queued-cancel",
        "false,initialized-cancel", "true,initialized-cancel",
        "false,parent-close", "true,parent-close",
        "false,pending-parent-close", "true,pending-parent-close",
        "false,closing-parent-creation", "true,closing-parent-creation",
        "false,completed-pending-parent-close", "true,completed-pending-parent-close",
        "false,cancelled-before-parent-close", "true,cancelled-before-parent-close"
    )
    fun bothResultsSettleOnOtherCreationPaths(mplex: Boolean, outcome: String) {
        val entered = CompletableFuture<Unit>()
        val initialization = CompletableFuture<Unit>()
        val earlyParent = CompletableFuture<Connection>()
        val blocked = CountDownLatch(1)
        val release = CountDownLatch(1)
        val protocol = "/test/stream-outcome/1.0.0"
        val binding = object : StrictProtocolBinding<Unit>(
            protocol,
            object : ProtocolHandler<Unit>(1, 1) {
                override fun onStartInitiator(stream: Stream): CompletableFuture<Unit> {
                    entered.complete(Unit)
                    return if (outcome == "initialized-cancel") initialization else CompletableFuture.completedFuture(Unit)
                }
                override fun onStartResponder(stream: Stream) = CompletableFuture.completedFuture(Unit)
            }
        ) {}
        val muxer = if (mplex) StreamMuxerProtocol.Mplex else StreamMuxerProtocol.getYamux()
        val server = host {
            network { listen("/ip4/127.0.0.1/tcp/0") }
            secureChannels { add(::NoiseXXSecureChannel) }
            muxers { +muxer }
            protocols { if (outcome != "negotiation-failure") +binding }
        }
        val client = host {
            secureChannels { add(::NoiseXXSecureChannel) }
            muxers { +muxer }
            protocols { +binding }
        }
        try {
            server.start().awaitProvisionalOutcome("Server startup", 10)
            client.start().awaitProvisionalOutcome("Client startup", 10)
            if (outcome == "early-cancel") {
                client.addConnectionHandler(
                    ConnectionHandler.create { connection ->
                        earlyParent.complete(connection)
                        check(release.await(10, SECONDS)) { "The test must release parent publication before stream creation" }
                    }
                )
            }
            val earlyChild = if (outcome == "early-cancel") {
                client.newStream<Unit>(listOf(protocol), server.peerId, server.listenAddresses().single())
            } else {
                null
            }
            val parent = if (earlyChild != null) {
                earlyParent.awaitProvisionalOutcome("Parent before stream creation is queued")
            } else {
                client.network.connect(server.peerId, server.listenAddresses().single()).awaitProvisionalOutcome("Parent dial")
            }
            val hold = checkNotNull(client.network.holdConnection(parent).awaitProvisionalOutcome("Parent hold"))
            if (outcome == "released-hold") hold.close()
            val parentClosedOnLoop = CompletableFuture<Unit>()
            val parentChildren = java.util.concurrent.CopyOnWriteArrayList<Stream>()
            if (outcome == "closing-parent-creation") {
                client.addStreamVisitor { stream -> if (stream.connection === parent) parentChildren += stream }
            }
            val closesOnLoop = outcome == "pending-parent-close" ||
                outcome == "completed-pending-parent-close" ||
                outcome == "cancelled-before-parent-close"
            if (outcome == "queued-cancel" || outcome == "parent-close" || outcome == "closing-parent-creation" || closesOnLoop) {
                (parent as ConnectionOverNetty).nettyChannel.eventLoop().submit {
                    blocked.countDown()
                    check(release.await(10, SECONDS)) { "The test must release queued child creation for $outcome" }
                    if (closesOnLoop) {
                        // Close on the parent's own loop, before the queued child creation task runs,
                        // so the muxer fails the still-pending child open from its close listener.
                        parent.close().forward(parentClosedOnLoop)
                    }
                }
                assertTrue(blocked.await(5, SECONDS), "The event loop must be held before creating the $outcome child")
            }
            val child = earlyChild ?: client.newStream<Unit>(listOf(protocol), hold)
            when (outcome) {
                "success" -> {
                    val stream = child.stream.awaitProvisionalOutcome("Successful child stream")
                    assertSame(parent, stream.connection)
                    assertEquals(Unit, child.controller.awaitProvisionalOutcome("Successful child controller"))
                    stream.close().awaitProvisionalOutcome("Successful child close")
                }
                "early-cancel" -> {
                    assertTrue(child.controller.cancel(false), "The ordinary caller must cancel before parent publication queues stream creation")
                    release.countDown()
                    val stream = child.stream.awaitProvisionalOutcome("Ordinary stream after early caller cancellation")
                    assertSame(parent, stream.connection)
                    assertTrue(child.controller.isCancelled, "Later creation must preserve the ordinary caller's cancellation")
                    stream.close().awaitProvisionalOutcome("Ordinary child close after early caller cancellation")
                }
                "negotiation-failure" -> {
                    val stream = child.stream.awaitProvisionalOutcome("Stream before protocol rejection")
                    val failure = child.controller.handle { _, cause -> cause }.awaitProvisionalOutcome("Rejected protocol controller")
                    assertInstanceOf(NoSuchRemoteProtocolException::class.java, failure)
                    stream.closeFuture().awaitProvisionalOutcome("Rejected child close")
                    (parent as ConnectionOverNetty).nettyChannel.eventLoop().submit {}.awaitProvisionalOutcome("Protocol rejection cleanup")
                    assertFalse(hold.promote(), "Protocol rejection must release the caller hold")
                }
                "released-hold" -> {
                    for (future in listOf(child.stream, child.controller)) {
                        val failure = future.handle { _, cause -> cause }.awaitProvisionalOutcome("Released hold result")
                        assertInstanceOf(ConnectionClosedException::class.java, failure)
                        assertEquals(
                            "Cannot open a provisional stream because its hold was released or its connection is closed or excluded from selection: $parent",
                            failure.message
                        )
                    }
                }
                "queued-cancel" -> {
                    assertTrue(child.controller.cancel(false), "Cancellation must settle the controller before queued creation runs")
                    val failure = child.stream.handle { _, cause -> cause }.awaitProvisionalOutcome("Queued cancellation stream result")
                    assertInstanceOf(CancellationException::class.java, if (failure is CompletionException) failure.cause else failure)
                    release.countDown()
                    assertTrue(child.controller.isCancelled)
                    assertFalse(hold.promote(), "Queued cancellation must release the caller hold")
                }
                "initialized-cancel" -> {
                    val stream = child.stream.awaitProvisionalOutcome("Initialized child stream")
                    entered.awaitProvisionalOutcome("Initiator initialization")
                    assertTrue(child.controller.cancel(false), "The pending initialized controller must accept cancellation")
                    stream.closeFuture().awaitProvisionalOutcome("Cancelled initialized child close")
                    assertSame(stream, child.stream.awaitProvisionalOutcome("Preserved published stream result"))
                    assertTrue(child.controller.isCancelled)
                    assertFalse(hold.promote(), "Initialized cancellation must release the caller hold")
                }
                "parent-close" -> {
                    val close = parent.close()
                    release.countDown()
                    close.awaitProvisionalOutcome("Parent close")
                    for (future in listOf(child.stream, child.controller)) {
                        val failure = future.handle { _, cause -> cause }.awaitProvisionalOutcome("Parent-closed child result")
                        assertInstanceOf(ConnectionClosedException::class.java, if (failure is CompletionException) failure.cause else failure)
                    }
                    assertFalse(hold.promote(), "A closed parent cannot be retained")
                }
                "pending-parent-close" -> {
                    // Registered before the failure, so it observes the controller at the moment the
                    // stream future fails: the documented order settles the controller first.
                    val controllerDoneWhenStreamFailed = CompletableFuture<Boolean>()
                    child.stream.whenComplete { _, failure ->
                        if (failure != null) controllerDoneWhenStreamFailed.complete(child.controller.isDone)
                    }
                    release.countDown()
                    parentClosedOnLoop.awaitProvisionalOutcome("Parent close before queued child creation")
                    val streamResult = child.stream.handle { _, cause -> cause }.awaitProvisionalOutcome("Pending child stream after parent close")
                    // The stream future is MuxHandler's dependent stage, so its failure may arrive wrapped,
                    // exactly as on an ordinary (non-provisional) StreamPromise.
                    val streamFailure = if (streamResult is CompletionException) streamResult.cause else streamResult
                    assertInstanceOf(
                        ConnectionClosedException::class.java,
                        streamFailure,
                        "The pending child stream must report the parent close so callers can select another parent"
                    )
                    assertEquals("Connection is closed", (streamFailure as Throwable).message)
                    assertTrue(
                        controllerDoneWhenStreamFailed.awaitProvisionalOutcome("Stream failure callback"),
                        "The controller must already be settled when a stream failure callback runs"
                    )
                    // The controller reports the cause itself, as it does when the source controller fails.
                    val controllerFailure = child.controller.handle { _, cause -> cause }.awaitProvisionalOutcome("Pending child controller after parent close")
                    assertInstanceOf(
                        ConnectionClosedException::class.java,
                        controllerFailure,
                        "The pending child controller must fail with the parent's ConnectionClosedException itself, not a wrapper"
                    )
                    assertEquals("Connection is closed", controllerFailure.message)
                    // The public API cannot separate the child's released provisional use from the closed
                    // parent here: both make promotion fail, and a closed parent is never retired.
                    assertFalse(hold.promote(), "A closed parent cannot be retained")
                }
                "closing-parent-creation" -> {
                    // The close is requested while child creation is queued behind the blocked loop, and the
                    // physical close is queued after it, so the child stream is created on a parent that is
                    // already excluded from selection.
                    // The parent's description includes its channel state, and the failure is built on the
                    // loop before the queued physical close runs, so capture it while the loop is still held.
                    val expected = "Cannot open a provisional stream because its hold was released or its connection is closed or excluded from selection: $parent"
                    parent.close()
                    release.countDown()
                    for ((name, future) in listOf("stream" to child.stream, "controller" to child.controller)) {
                        val failure = future.handle { _, cause -> cause }.awaitProvisionalOutcome("Child $name created on a closing parent")
                        assertInstanceOf(
                            ConnectionClosedException::class.java,
                            failure,
                            "The child $name created on a closing parent must report the closed selection itself"
                        )
                        assertEquals(expected, failure.message)
                    }
                    val created = parentChildren.single()
                    created.closeFuture().awaitProvisionalOutcome("Created child close on a closing parent")
                    parent.closeFuture().awaitProvisionalOutcome("Parent close after child creation")
                    assertFalse(hold.promote(), "A closed parent cannot be retained")
                }
                "completed-pending-parent-close" -> {
                    // The caller settles the controller itself while child creation is queued; the parent
                    // close then fails the source stream. The caller's completed outcome must survive it.
                    assertTrue(child.controller.complete(Unit), "The caller must complete the pending controller")
                    release.countDown()
                    parentClosedOnLoop.awaitProvisionalOutcome("Parent close after caller completion")
                    val streamResult = child.stream.handle { _, cause -> cause }.awaitProvisionalOutcome("Completed child stream after parent close")
                    val streamFailure = if (streamResult is CompletionException) streamResult.cause else streamResult
                    assertInstanceOf(
                        ConnectionClosedException::class.java,
                        streamFailure,
                        "The stream of a caller-completed child must still report the parent close"
                    )
                    assertEquals("Connection is closed", (streamFailure as Throwable).message)
                    val controllerFailure = child.controller.handle { _, cause -> cause }.awaitProvisionalOutcome("Completed child controller")
                    assertNull(controllerFailure, "A later stream failure must not replace the caller's completed controller")
                    assertFalse(child.controller.isCompletedExceptionally, "The caller's completed controller must keep its outcome")
                    assertFalse(hold.promote(), "A closed parent cannot be retained")
                }
                "cancelled-before-parent-close" -> {
                    // Cancelling abandons the child at once, so its queued creation is cancelled before the
                    // parent closes and the parent's close never reaches this child.
                    assertTrue(child.controller.cancel(false), "The caller must cancel the queued child")
                    assertFalse(parent.closeFuture().isDone, "The parent must still be open when the caller cancels")
                    assertFalse(hold.promote(), "Caller cancellation must release the hold while its parent is still open")
                    release.countDown()
                    parentClosedOnLoop.awaitProvisionalOutcome("Parent close after caller cancellation")
                    val streamResult = child.stream.handle { _, cause -> cause }.awaitProvisionalOutcome("Cancelled child stream after parent close")
                    val streamFailure = if (streamResult is CompletionException) streamResult.cause else streamResult
                    assertInstanceOf(
                        CancellationException::class.java,
                        streamFailure,
                        "The cancelled child stream must report the cancellation, not the later parent close"
                    )
                    // The cancellation comes from cancelling the queued open itself, which carries no message.
                    assertNull((streamFailure as Throwable).message, "The cancelled child stream must carry the bare cancellation")
                    assertTrue(child.controller.isCancelled, "A later parent close must not replace the caller's cancellation")
                    assertInstanceOf(
                        CancellationException::class.java,
                        child.controller.handle { _, cause -> cause }.awaitProvisionalOutcome("Cancelled child controller")
                    )
                    assertFalse(hold.promote(), "A released hold on a closed parent cannot be retained")
                }
                else -> fail<Unit>("Unknown stream creation outcome: $outcome")
            }
            hold.close()
            hold.close()
        } finally {
            release.countDown()
            initialization.complete(Unit)
            try {
                client.stop().awaitProvisionalOutcome("Client shutdown", 10)
            } finally {
                server.stop().awaitProvisionalOutcome("Server shutdown", 10)
            }
        }
    }
}

private fun <T> Future<T>.awaitProvisionalOutcome(step: String, seconds: Long = 5): T =
    try {
        get(seconds, SECONDS)
    } catch (failure: TimeoutException) {
        throw AssertionError("$step did not finish within $seconds seconds", failure)
    }
