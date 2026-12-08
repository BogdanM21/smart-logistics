package com.smartlogistics.testsupport;

import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Synchronizes after both actual vehicle SELECTs, before either service can flush an UPDATE. */
public final class OptimisticReadProbe implements AutoCloseable {
  private static final ThreadLocal<OptimisticReadProbe> CURRENT = new ThreadLocal<>();
  private final long id;
  private final CyclicBarrier barrier;
  private final AtomicBoolean captured = new AtomicBoolean();

  public OptimisticReadProbe(long id, CyclicBarrier barrier) {
    this.id = id;
    this.barrier = barrier;
    CURRENT.set(this);
  }

  static void afterQuery(String sql, Map<Integer, Object> parameters) {
    var probe = CURRENT.get();
    if (probe != null
        && sql.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ").contains("from vehicle ")
        && parameters.values().stream()
            .anyMatch(v -> v instanceof Number n && n.longValue() == probe.id)
        && probe.captured.compareAndSet(false, true)) {
      try {
        probe.barrier.await(8, TimeUnit.SECONDS);
      } catch (Exception e) {
        throw new AssertionError("Two real vehicle reads did not overlap", e);
      }
    }
  }

  @Override
  public void close() {
    CURRENT.remove();
  }
}
