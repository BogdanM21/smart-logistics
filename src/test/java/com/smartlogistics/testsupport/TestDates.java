package com.smartlogistics.testsupport;

import java.time.LocalDate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Persistent, serialized test-only allocation. Never deletes application rows. */
public final class TestDates {
  private TestDates() {}

  public static LocalDate next(JdbcTemplate jdbc, PlatformTransactionManager manager) {
    if (!TestDatabaseSafetyPostProcessor.SCHEMA.equals(
        jdbc.queryForObject("SELECT DATABASE()", String.class)))
      throw new IllegalStateException(
          "Test date allocation is restricted to the dedicated test schema");
    jdbc.execute(
        "CREATE TABLE IF NOT EXISTS harness_test_date_allocator (slot INT PRIMARY KEY, last_date"
            + " DATE NOT NULL)");
    jdbc.update(
        "INSERT IGNORE INTO harness_test_date_allocator(slot,last_date) VALUES (1,'2100-01-01')");
    TransactionTemplate transaction = new TransactionTemplate(manager);
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    return transaction.execute(
        status -> {
          LocalDate reserved =
              jdbc.queryForObject(
                  "SELECT last_date FROM harness_test_date_allocator WHERE slot=1 FOR UPDATE",
                  LocalDate.class);
          LocalDate existing =
              jdbc.queryForObject("SELECT MAX(service_date) FROM planning_day", LocalDate.class);
          LocalDate next =
              (existing != null && existing.isAfter(reserved) ? existing : reserved).plusDays(1);
          jdbc.update("UPDATE harness_test_date_allocator SET last_date=? WHERE slot=1", next);
          return next;
        });
  }
}
