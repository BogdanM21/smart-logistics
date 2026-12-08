package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class StoredPlanValidationIntegrationTest extends IntegrationSupport {
  @Test
  void confirmRejectsPersistedTotalsSnapshotsMissingOutcomeAndWrongStopWithoutBusinessWrites() {
    for (String corruption : new String[] {"total", "snapshot", "missing", "stop"}) {
      var s = scenario();
      var a = parcel(s, s.a(), 100);
      var b = parcel(s, s.b(), 100);
      var plan = planning.generate(s.day());
      var day = days.find(s.day());
      switch (corruption) {
        case "total" ->
            jdbc.update("UPDATE transport_plan SET total_cost=total_cost+1 WHERE id=?", plan.id());
        case "snapshot" ->
            jdbc.update(
                "UPDATE plan_shipment SET weight_g=weight_g+1 WHERE plan_id=? AND shipment_id=?",
                plan.id(),
                a.id());
        case "missing" ->
            jdbc.update(
                "DELETE FROM plan_shipment WHERE plan_id=? AND shipment_id=?", plan.id(), a.id());
        case "stop" -> {
          Long wrong =
              jdbc.queryForObject(
                  "SELECT ps.stop_id FROM plan_shipment ps WHERE ps.plan_id=? AND ps.shipment_id=?",
                  Long.class,
                  plan.id(),
                  b.id());
          jdbc.update(
              "UPDATE plan_shipment SET stop_id=? WHERE plan_id=? AND shipment_id=?",
              wrong,
              plan.id(),
              a.id());
        }
      }
      assertThrows(IllegalStateException.class, () -> data.confirm(plan.id(), false, "TEST"));
      assertEquals(day, days.find(s.day()));
      assertEquals(a, shipments.get(a.id()));
      assertEquals(b, shipments.get(b.id()));
      assertEquals("DRAFT", data.get(plan.id()).status());
    }
  }

  @Test
  void confirmRejectsForeignPersistedEdgeAndNodeWithoutSealingDay() {
    for (String corruption : new String[] {"edge", "node"}) {
      var foreign = scenario();
      var s = scenario();
      var p = parcel(s, s.a(), 100);
      var plan = planning.generate(s.day());
      var before = days.find(s.day());
      Long leg =
          jdbc.queryForObject(
              "SELECT MIN(l.id) FROM route_leg l JOIN route r ON r.id=l.route_id WHERE r.plan_id=?",
              Long.class,
              plan.id());
      if (corruption.equals("edge")) {
        Long edge =
            jdbc.queryForObject(
                "SELECT MIN(id) FROM road_edge WHERE network_version_id=?",
                Long.class,
                foreign.network());
        jdbc.update(
            "UPDATE route_leg_edge SET edge_id=? WHERE leg_id=? AND edge_sequence=0", edge, leg);
      } else {
        Long node =
            jdbc.queryForObject(
                "SELECT MIN(id) FROM network_node WHERE network_version_id=?",
                Long.class,
                foreign.network());
        jdbc.update("UPDATE route_leg SET from_node_id=? WHERE id=?", node, leg);
      }
      assertThrows(IllegalStateException.class, () -> data.confirm(plan.id(), false, "TEST"));
      assertEquals(before, days.find(s.day()));
      assertEquals(p, shipments.get(p.id()));
      assertEquals("DRAFT", data.get(plan.id()).status());
    }
  }
}
