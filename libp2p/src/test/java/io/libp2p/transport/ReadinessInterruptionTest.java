package io.libp2p.transport;

import io.libp2p.core.Host;
import io.libp2p.core.crypto.KeyType;
import io.libp2p.core.dsl.Builder;
import io.netty.channel.DefaultEventLoop;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Provider;
import java.security.Security;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import kotlin.Unit;

public class ReadinessInterruptionTest {
    @org.junit.jupiter.api.Test
    void stopDoesNotInterruptSuccessfulStartCallback() throws Exception {
        java.nio.file.Path output = java.nio.file.Files.createTempFile("ReadinessInterruptionTest-", ".log");
        Process child = null;
        try {
            child = new ProcessBuilder(
                java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xmx128m", "-Dio.netty.eventLoopThreads=1", "-cp",
                System.getProperty("java.class.path"), ReadinessInterruptionTest.class.getName())
                .redirectErrorStream(true).redirectOutput(output.toFile()).start();
            org.junit.jupiter.api.Assertions.assertTrue(child.waitFor(60, TimeUnit.SECONDS), "Child did not finish");
            String log = java.nio.file.Files.readString(output);
            System.out.print(log);
            org.junit.jupiter.api.Assertions.assertEquals(0, child.exitValue(), log);
        } finally {
            if (child != null) {
                child.descendants().forEach(ProcessHandle::destroyForcibly);
                child.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
            }
            java.nio.file.Files.deleteIfExists(output);
        }
    }

    static final CountDownLatch providerEntered = new CountDownLatch(1);
    static final CountDownLatch providerRelease = new CountDownLatch(1);
    static final AtomicBoolean first = new AtomicBoolean(true);
    static class Digest extends MessageDigest {
        final MessageDigest delegate;
        Digest() throws Exception { super("SHA-256"); delegate = MessageDigest.getInstance("SHA-256", "SUN"); }
        protected int engineGetDigestLength() {
            if (first.compareAndSet(true, false)) {
                providerEntered.countDown();
                try { if (!providerRelease.await(30, TimeUnit.SECONDS)) throw new AssertionError("Provider not released"); }
                catch (InterruptedException e) { throw new AssertionError("Shared provider interrupted", e); }
            }
            return delegate.getDigestLength();
        }
        protected void engineUpdate(byte b) { delegate.update(b); }
        protected void engineUpdate(byte[] b, int o, int n) { delegate.update(b, o, n); }
        protected byte[] engineDigest() { return delegate.digest(); }
        protected void engineReset() { delegate.reset(); }
    }
    static Host build() {
        Builder b = new Builder();
        b.identity(i -> { i.random(KeyType.ED25519); return Unit.INSTANCE; });
        return b.build(Builder.Defaults.Standard);
    }
    public static void main(String[] args) throws Exception {
        Provider provider = new Provider("R96ReviewDigest", "1.0", "Owned real SHA-256 gate") {{
            putService(new Service(this, "MessageDigest", "SHA-256", Digest.class.getName(), null, null) {
                public Object newInstance(Object parameter) throws NoSuchAlgorithmException {
                    try { return new Digest(); }
                    catch (Exception e) { throw new NoSuchAlgorithmException("Cannot create owned SHA-256 delegate", e); }
                }
            });
        }};
        DefaultEventLoop loop = new DefaultEventLoop();
        Host host = null;
        CountDownLatch callbackEntered = new CountDownLatch(1);
        CountDownLatch callbackRelease = new CountDownLatch(1);
        AtomicReference<Throwable> interrupted = new AtomicReference<>();
        try {
            loop.submit(() -> {}).get(5, TimeUnit.SECONDS);
            Security.insertProviderAt(provider, 1);
            host = loop.submit((Callable<Host>)ReadinessInterruptionTest::build).get(10, TimeUnit.SECONDS);
            if (!providerEntered.await(10, TimeUnit.SECONDS)) throw new AssertionError("Provider did not enter");
            CompletableFuture<Void> callback = host.start().thenRun(() -> {
                System.out.println("CALLBACK_STARTED=" + Thread.currentThread().getName());
                callbackEntered.countDown();
                try {
                    if (!callbackRelease.await(10, TimeUnit.SECONDS)) throw new AssertionError("Caller callback not released");
                } catch (InterruptedException e) {
                    interrupted.set(e);
                }
            });
            providerRelease.countDown();
            if (!callbackEntered.await(10, TimeUnit.SECONDS)) throw new AssertionError("Startup callback did not enter");
            host.stop().get(10, TimeUnit.SECONDS);
            callbackRelease.countDown();
            callback.get(10, TimeUnit.SECONDS);
            System.out.println("CALLER_CALLBACK_INTERRUPTED_BY_HOST_STOP=" + (interrupted.get() != null));
            if (interrupted.get() != null) throw new AssertionError("Host.stop interrupted caller code attached to an already successful start future", interrupted.get());
        } finally {
            providerRelease.countDown(); callbackRelease.countDown();
            if (host != null) host.stop().get(10, TimeUnit.SECONDS);
            Security.removeProvider(provider.getName());
            loop.shutdownGracefully(0, 5, TimeUnit.SECONDS).get(10, TimeUnit.SECONDS);
        }
    }
}
