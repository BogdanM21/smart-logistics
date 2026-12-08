package com.smartlogistics.testsupport;

import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.common.BusinessException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.*;
import org.springframework.transaction.support.TransactionTemplate;

public final class LockRace {
  static final ThreadLocal<Binding> CURRENT = new ThreadLocal<>();
  final CountDownLatch locked = new CountDownLatch(1), release = new CountDownLatch(1);
  final AtomicBoolean captured = new AtomicBoolean(), secondInLockQuery = new AtomicBoolean();
  final AtomicLong secondConnection = new AtomicLong();

  record Binding(LockRace probe, String table, long id, boolean first) {
    boolean matches(String sql, Map<Integer, Object> parameters) {
      String lower = sql.toLowerCase(Locale.ROOT);
      return lower.contains(table)
          && lower.contains("for update")
          && parameters.values().stream()
              .anyMatch(v -> v instanceof Number n && n.longValue() == id);
    }
  }

  public record Attempt<T>(T value, Throwable failure) {
    public T success() {
      if (failure != null) throw new AssertionError("Unexpected operation failure", failure);
      return value;
    }

    public int status() {
      if (failure == null) return 200;
      if (failure instanceof BusinessException e) return e.getStatus();
      throw new AssertionError(failure);
    }
  }

  public record Result<A, B>(Attempt<A> first, Attempt<B> second) {}

  public static <A, B> Result<A, B> run(
      JdbcTemplate jdbc,
      PlatformTransactionManager manager,
      String table,
      long id,
      Callable<A> first,
      Callable<B> second)
      throws Exception {
    LockRace probe = new LockRace();
    var pool = Executors.newFixedThreadPool(2);
    var observer = Executors.newSingleThreadScheduledExecutor();
    Future<Attempt<A>> a = null;
    Future<Attempt<B>> b = null;
    try {
      a =
          pool.submit(
              () -> probe.execute(jdbc, manager, new Binding(probe, table, id, true), first));
      await(probe.locked, "first actual SELECT FOR UPDATE");
      b =
          pool.submit(
              () -> probe.execute(jdbc, manager, new Binding(probe, table, id, false), second));
      CompletableFuture<Void> waiting = new CompletableFuture<>();
      Future<Attempt<B>> contender = b;
      observer.scheduleWithFixedDelay(
          () -> {
            try {
              long connection = probe.secondConnection.get();
              if (connection != 0 && probe.secondInLockQuery.get()) {
                Integer count =
                    jdbc.queryForObject(
                        """
                        SELECT COUNT(*) FROM performance_schema.data_lock_waits w
                        JOIN performance_schema.data_locks l ON l.ENGINE=w.ENGINE AND l.ENGINE_LOCK_ID=w.REQUESTING_ENGINE_LOCK_ID
                        JOIN performance_schema.threads t ON t.THREAD_ID=w.REQUESTING_THREAD_ID
                        WHERE t.PROCESSLIST_ID=? AND l.OBJECT_SCHEMA=DATABASE() AND l.OBJECT_NAME=?
                          AND l.INDEX_NAME='PRIMARY' AND l.LOCK_DATA=?
                        """,
                        Integer.class,
                        connection,
                        table,
                        String.valueOf(id));
                if (count != null && count > 0) waiting.complete(null);
              }
              if (contender.isDone() && !waiting.isDone())
                waiting.completeExceptionally(
                    new AssertionError(
                        "Contender completed without observed SELECT FOR UPDATE wait"));
            } catch (Throwable failure) {
              waiting.completeExceptionally(failure);
            }
          },
          0,
          20,
          TimeUnit.MILLISECONDS); // bounded condition polling, never sleep-based winner selection
      try {
        waiting.get(8, TimeUnit.SECONDS);
      } catch (Exception failure) {
        throw new AssertionError("No actual MySQL lock wait observed", failure);
      }
      probe.release.countDown();
      return new Result<>(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
    } finally {
      probe.release.countDown();
      observer.shutdownNow();
      pool.shutdownNow();
    }
  }

  private <T> Attempt<T> execute(
      JdbcTemplate jdbc, PlatformTransactionManager manager, Binding binding, Callable<T> action) {
    CURRENT.set(binding);
    try {
      TransactionTemplate tx = new TransactionTemplate(manager);
      tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
      tx.setTimeout(20);
      return new Attempt<>(
          tx.execute(
              status -> {
                if (!binding.first())
                  secondConnection.set(
                      Objects.requireNonNull(
                          jdbc.queryForObject("SELECT CONNECTION_ID()", Long.class)));
                try {
                  return action.call();
                } catch (RuntimeException e) {
                  throw e;
                } catch (Exception e) {
                  throw new IllegalStateException(e);
                }
              }),
          null);
    } catch (Throwable failure) {
      return new Attempt<>(null, failure);
    } finally {
      CURRENT.remove();
    }
  }

  static void await(CountDownLatch latch, String stage) {
    try {
      assertTrue(latch.await(15, TimeUnit.SECONDS), "Timed out: " + stage);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AssertionError(e);
    }
  }
}
