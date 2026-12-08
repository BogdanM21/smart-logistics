package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TestIsolationIntegrationTest extends IntegrationSupport {
  @Test
  void databaseIdentityAndPrivilegesAreTestOnly() {
    assertEquals("smart_logistics_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    assertTrue(
        jdbc.queryForObject("SELECT CURRENT_USER()", String.class)
            .startsWith("smart_logistics_test_user@"));
    for (String grant : jdbc.queryForList("SHOW GRANTS", String.class)) {
      assertFalse(
          grant.contains("ON *.*") && !grant.startsWith("GRANT USAGE "),
          "Test user has global data privileges");
      assertFalse(grant.contains("ON `smart_logistics`."), "Test user can access main schema");
    }
  }

  @Test
  void dateAllocationAdvancesBeyondPersistentDatabaseState() {
    var s = scenario();
    LocalDate previous =
        jdbc.queryForObject("SELECT MAX(service_date) FROM planning_day", LocalDate.class);
    Long next = newDay(s.network());
    assertTrue(days.find(next).serviceDate().isAfter(previous));
    Long again = newDay(s.network());
    assertTrue(days.find(again).serviceDate().isAfter(days.find(next).serviceDate()));
  }
}
