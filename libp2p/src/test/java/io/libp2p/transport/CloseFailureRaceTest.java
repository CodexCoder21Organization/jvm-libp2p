package io.libp2p.transport;

import io.libp2p.core.Host;
import io.libp2p.core.Libp2pException;
import io.libp2p.core.crypto.KeyType;
import io.libp2p.core.dsl.Builder;
import io.netty.channel.DefaultEventLoop;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Provider;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
import kotlin.Unit;

public class CloseFailureRaceTest {
  @org.junit.jupiter.api.Test
  void concurrentCloseReportsClosedToEveryPendingObserver() throws Exception {
    java.nio.file.Path output = java.nio.file.Files.createTempFile("CloseFailureRaceTest-", ".log");
    Process child = null;
    try {
      child =
          new ProcessBuilder(
                  java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                  "-Xmx128m",
                  "-Dio.netty.eventLoopThreads=1",
                  "-cp",
                  System.getProperty("java.class.path"),
                  CloseFailureRaceTest.class.getName())
              .redirectErrorStream(true)
              .redirectOutput(output.toFile())
              .start();
      org.junit.jupiter.api.Assertions.assertTrue(
          child.waitFor(110, TimeUnit.SECONDS), "Child did not finish");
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

  static final CountDownLatch entered = new CountDownLatch(1);
  static final CountDownLatch release = new CountDownLatch(1);
  static final AtomicBoolean first = new AtomicBoolean(true);

  static class Digest extends MessageDigest {
    final MessageDigest delegate;

    Digest() throws Exception {
      super("SHA-256");
      delegate = MessageDigest.getInstance("SHA-256", "SUN");
    }

    protected int engineGetDigestLength() {
      if (first.compareAndSet(true, false)) {
        entered.countDown();
        try {
          if (!release.await(90, TimeUnit.SECONDS))
            throw new AssertionError("Provider not released");
        } catch (InterruptedException e) {
          throw new AssertionError("Shared provider interrupted", e);
        }
      }
      return delegate.getDigestLength();
    }

    protected void engineUpdate(byte b) {
      delegate.update(b);
    }

    protected void engineUpdate(byte[] b, int o, int n) {
      delegate.update(b, o, n);
    }

    protected byte[] engineDigest() {
      return delegate.digest();
    }

    protected void engineReset() {
      delegate.reset();
    }
  }

  static Host build() {
    Builder b = new Builder();
    b.identity(
        i -> {
          i.random(KeyType.ED25519);
          return Unit.INSTANCE;
        });
    return b.build(Builder.Defaults.Standard);
  }

  static Throwable cause(CompletableFuture<?> f) throws Exception {
    try {
      f.get(5, TimeUnit.SECONDS);
      throw new AssertionError("Closed host became ready");
    } catch (ExecutionException e) {
      Throwable t = e;
      while (t.getCause() != null) t = t.getCause();
      return t;
    }
  }

  public static void main(String[] args) throws Exception {
    Provider p =
        new Provider("R96RaceDigest", "1.0", "Owned real SHA-256 gate") {
          {
            putService(
                new Service(this, "MessageDigest", "SHA-256", Digest.class.getName(), null, null) {
                  public Object newInstance(Object parameter) throws NoSuchAlgorithmException {
                    try {
                      return new Digest();
                    } catch (Exception e) {
                      throw new NoSuchAlgorithmException("Cannot create owned digest", e);
                    }
                  }
                });
          }
        };
    DefaultEventLoop loop = new DefaultEventLoop();
    ExecutorService closers = Executors.newFixedThreadPool(8);
    List<Host> hosts = new ArrayList<>();
    AtomicInteger wrong = new AtomicInteger();
    int total = 0;
    try (java.net.ServerSocket endpoint =
        new java.net.ServerSocket(0, 0, java.net.InetAddress.getByName("127.0.0.1"))) {
      loop.submit(() -> {}).get(5, TimeUnit.SECONDS);
      Security.insertProviderAt(p, 1);
      Host seed =
          loop.submit((Callable<Host>) CloseFailureRaceTest::build).get(10, TimeUnit.SECONDS);
      hosts.add(seed);
      if (!entered.await(10, TimeUnit.SECONDS)) throw new AssertionError("Provider not entered");
      for (int wave = 0; wave < 80; wave++) {
        List<CompletableFuture<Void>> tasks = new ArrayList<>();
        List<Host> batch = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
          Host h =
              loop.submit((Callable<Host>) CloseFailureRaceTest::build).get(10, TimeUnit.SECONDS);
          hosts.add(h);
          batch.add(h);
        }
        for (Host h : batch) {
          CompletableFuture<Void> starting = h.start();
          CompletableFuture<?> ready = h.getNetwork().getTransports().get(0).ready();
          CompletableFuture<?> readyAgain = h.getNetwork().getTransports().get(0).ready();
          CompletableFuture<?> listening =
              h.getNetwork()
                  .listen(new io.libp2p.core.multiformats.Multiaddr("/ip4/127.0.0.1/tcp/0"));
          CompletableFuture<?> dialing =
              h.getNetwork()
                  .connect(
                      h.getPeerId(),
                      new io.libp2p.core.multiformats.Multiaddr(
                          "/ip4/127.0.0.1/tcp/" + endpoint.getLocalPort()));
          if (starting.isDone() || ready.isDone() || listening.isDone() || dialing.isDone())
            throw new AssertionError(
                "An operation completed before shared preparation was released");
          tasks.add(
              CompletableFuture.runAsync(
                  () -> {
                    try {
                      h.stop().get(10, TimeUnit.SECONDS);
                      Throwable c = cause(starting);
                      if (!(c instanceof Libp2pException)
                          || !"Transport is closed".equals(c.getMessage())) {
                        int n = wrong.incrementAndGet();
                        if (n <= 3) c.printStackTrace(System.out);
                      }
                      for (CompletableFuture<?> observer :
                          List.of(ready, readyAgain, listening, dialing)) {
                        Throwable rc = cause(observer);
                        if (rc.getClass() != c.getClass()
                            || !Objects.equals(rc.getMessage(), c.getMessage()))
                          throw new AssertionError("Inconsistent observers: " + c + " / " + rc);
                      }
                    } catch (Exception e) {
                      throw new CompletionException(e);
                    }
                  },
                  closers));
        }
        CompletableFuture.allOf(tasks.toArray(new CompletableFuture[0])).get(20, TimeUnit.SECONDS);
        hosts.removeAll(batch);
        total += batch.size();
        if (wrong.get() > 0) break;
      }
      System.out.println("STOPPED_HOSTS=" + total + " WRONG_CLOSE_FAILURES=" + wrong.get());
      if (wrong.get() > 0)
        throw new AssertionError("Host.stop exposed an interrupt instead of the closed error");
    } finally {
      release.countDown();
      for (Host h : hosts) h.stop().get(10, TimeUnit.SECONDS);
      closers.shutdownNow();
      if (!closers.awaitTermination(10, TimeUnit.SECONDS))
        throw new AssertionError("Closers did not stop");
      Security.removeProvider(p.getName());
      loop.shutdownGracefully(0, 5, TimeUnit.SECONDS).get(10, TimeUnit.SECONDS);
    }
  }
}
