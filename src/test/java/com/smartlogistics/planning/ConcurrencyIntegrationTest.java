package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.network.dto.*;
import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.entity.Priority;
import com.smartlogistics.testsupport.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

@Import(LockProbeConfiguration.class)
class ConcurrencyIntegrationTest extends IntegrationSupport {
  private <A, B> LockRace.Result<A, B> race(
      Long day, java.util.concurrent.Callable<A> first, java.util.concurrent.Callable<B> second)
      throws Exception {
    return LockRace.run(jdbc, testTransactions, "planning_day", day, first, second);
  }

  @Test
  void twoConfirmsHaveExactlyOneCommittedWinner() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var p1 = planning.generate(s.day());
    var p2 = planning.generate(s.day());
    long rev = days.find(s.day()).inputRevision();
    var result =
        race(
            s.day(),
            () -> data.confirm(p1.id(), false, "TEST"),
            () -> data.confirm(p2.id(), false, "TEST"));
    assertEquals("CONFIRMED", result.first().success().status());
    assertEquals(409, result.second().status());
    assertEquals(p1.id(), days.find(s.day()).activePlanId());
    assertEquals(rev + 1, days.find(s.day()).inputRevision());
    assertEquals(p.version() + 1, shipments.get(p.id()).version());
    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM transport_plan WHERE day_id=? AND status='CONFIRMED'",
            Integer.class,
            s.day()));
  }

  @Test
  void graphReplacementAndPublishSerializeOnTheSameParent() throws Exception {
    var s = scenario();
    Long depot = jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class);
    Long network = networks.create(new CreateNetworkRequest(depot)).id();
    var graph =
        new UpdateNetworkGraphRequest(
            List.of(depot, s.a()), List.of(new RoadEdgeRequest(depot, s.a(), 777L, 10L)));
    var result =
        LockRace.run(
            jdbc,
            testTransactions,
            "road_network_version",
            network,
            () -> networks.updateGraph(network, graph),
            () -> networks.publish(network));
    result.first().success();
    assertEquals(777, result.second().success().edges().getFirst().distanceM());
    var saved = networks.findById(network);
    assertEquals("PUBLISHED", saved.status().name());
    assertTrue(saved.nodes().stream().allMatch(n -> n.code() != null));
  }

  @Test
  void simultaneousReschedulesCannotMoveTheSameVersionTwice() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    Long a = newDay(s.network()), b = newDay(s.network());
    long rev = days.find(s.day()).inputRevision();
    var result =
        race(
            s.day(),
            () ->
                shipments.reschedule(
                    p.id(), new ShipmentRequests.Reschedule(p.version(), s.day(), a)),
            () ->
                shipments.reschedule(
                    p.id(), new ShipmentRequests.Reschedule(p.version(), s.day(), b)));
    assertEquals(a, result.first().success().dayId());
    assertEquals(409, result.second().status());
    assertEquals(a, shipments.get(p.id()).dayId());
    assertEquals(1, days.find(a).inputRevision());
    assertEquals(0, days.find(b).inputRevision());
    assertEquals(rev + 1, days.find(s.day()).inputRevision());
    assertEquals(p.version() + 1, shipments.get(p.id()).version());
  }

  @Test
  void editBeforeConfirmMakesTheDraftStaleWithoutReservingShipments() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var draft = planning.generate(s.day());
    long rev = days.find(s.day()).inputRevision();
    var result =
        race(
            s.day(),
            () ->
                shipments.edit(
                    p.id(),
                    new ShipmentRequests.Edit(
                        p.reference(), s.a(), 200L, Priority.NORMAL, p.version())),
            () -> data.confirm(draft.id(), false, "TEST"));
    result.first().success();
    assertEquals(409, result.second().status());
    assertEquals(200, shipments.get(p.id()).weightG());
    assertEquals("READY", shipments.get(p.id()).status());
    assertEquals("OPEN", days.find(s.day()).state());
    assertEquals(rev + 1, days.find(s.day()).inputRevision());
  }

  @Test
  void routeStartWinsOverCancellationWithoutMixedStates() throws Exception {
    var s = scenario();
    parcel(s, s.a(), 100);
    var plan = data.confirm(planning.generate(s.day()).id(), false, "TEST");
    var route = plan.routes().getFirst();
    var result = race(s.day(), () -> execution.start(route.id()), () -> data.cancel(plan.id()));
    result.first().success();
    assertEquals(409, result.second().status());
    assertEquals("IN_PROGRESS", data.get(plan.id()).routes().getFirst().status());
    assertEquals("SEALED", days.find(s.day()).state());
  }

  @Test
  void doubleDeliveryCommitsOnlyOneShipmentVersionChange() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var plan = data.confirm(planning.generate(s.day()).id(), false, "TEST");
    var route = plan.routes().getFirst();
    execution.start(route.id());
    long version = shipments.get(p.id()).version();
    Long stop = route.stops().getFirst().id();
    var result =
        race(
            s.day(),
            () -> execution.deliver(route.id(), stop),
            () -> execution.deliver(route.id(), stop));
    result.first().success();
    result.second().success();
    assertEquals(version + 1, shipments.get(p.id()).version());
    assertEquals("DELIVERED", shipments.get(p.id()).status());
  }

  @Test
  void rescheduleBeforeConfirmInvalidatesSourceDraft() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var plan = planning.generate(s.day());
    Long target = newDay(s.network());
    long rev = days.find(s.day()).inputRevision();
    var result =
        race(
            s.day(),
            () ->
                shipments.reschedule(
                    p.id(), new ShipmentRequests.Reschedule(p.version(), s.day(), target)),
            () -> data.confirm(plan.id(), false, "TEST"));
    result.first().success();
    assertEquals(409, result.second().status());
    assertEquals(target, shipments.get(p.id()).dayId());
    assertEquals("OPEN", days.find(s.day()).state());
    assertEquals(rev + 1, days.find(s.day()).inputRevision());
    assertEquals(1, days.find(target).inputRevision());
    assertEquals(p.version() + 1, shipments.get(p.id()).version());
  }

  @Test
  void confirmBeforeEditRejectsEditWithoutAnExtraVersionChange() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var plan = planning.generate(s.day());
    long rev = days.find(s.day()).inputRevision();
    var result =
        race(
            s.day(),
            () -> data.confirm(plan.id(), false, "TEST"),
            () ->
                shipments.edit(
                    p.id(),
                    new ShipmentRequests.Edit(
                        p.reference(), s.a(), 200L, Priority.NORMAL, p.version())));
    result.first().success();
    assertEquals(409, result.second().status());
    assertEquals(100, shipments.get(p.id()).weightG());
    assertEquals(p.version() + 1, shipments.get(p.id()).version());
    assertEquals(rev + 1, days.find(s.day()).inputRevision());
  }

  @Test
  void confirmBeforeRescheduleKeepsTargetRevisionUnchanged() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var plan = planning.generate(s.day());
    Long target = newDay(s.network());
    var result =
        race(
            s.day(),
            () -> data.confirm(plan.id(), false, "TEST"),
            () ->
                shipments.reschedule(
                    p.id(), new ShipmentRequests.Reschedule(p.version(), s.day(), target)));
    result.first().success();
    assertEquals(409, result.second().status());
    assertEquals(s.day(), shipments.get(p.id()).dayId());
    assertEquals(0, days.find(target).inputRevision());
  }

  @Test
  void cancelBeforeStartLeavesAllRoutesCancelled() throws Exception {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var plan = data.confirm(planning.generate(s.day()).id(), false, "TEST");
    long rev = days.find(s.day()).inputRevision();
    long version = shipments.get(p.id()).version();
    var result =
        race(
            s.day(),
            () -> data.cancel(plan.id()),
            () -> execution.start(plan.routes().getFirst().id()));
    result.first().success();
    assertEquals(409, result.second().status());
    assertEquals("CANCELLED", data.get(plan.id()).routes().getFirst().status());
    assertEquals("READY", shipments.get(p.id()).status());
    assertEquals(version + 1, shipments.get(p.id()).version());
    assertEquals(rev + 1, days.find(s.day()).inputRevision());
    assertNull(days.find(s.day()).activePlanId());
  }

  @Test
  void publishBeforeReplacementMakesReplacementConflict() throws Exception {
    var s = scenario();
    Long depot = jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class);
    Long network = networks.create(new CreateNetworkRequest(depot)).id();
    var graph =
        new UpdateNetworkGraphRequest(
            List.of(depot, s.a()), List.of(new RoadEdgeRequest(depot, s.a(), 777L, 10L)));
    networks.updateGraph(network, graph);
    var result =
        LockRace.run(
            jdbc,
            testTransactions,
            "road_network_version",
            network,
            () -> networks.publish(network),
            () -> networks.updateGraph(network, graph));
    assertEquals("PUBLISHED", result.first().success().status().name());
    assertEquals(409, result.second().status());
    assertEquals(777, networks.findById(network).edges().getFirst().distanceM());
  }

  @Test
  void overlapProbeRejectsAContenderWhichOmitsItsLockQuery() {
    var s = scenario();
    assertThrows(
        AssertionError.class,
        () ->
            race(
                s.day(),
                () -> days.lock(s.day()).getId(),
                () ->
                    jdbc.queryForObject(
                        "SELECT id FROM planning_day WHERE id=?", Long.class, s.day())));
    assertEquals(
        "OPEN",
        days.find(s.day())
            .state()); // deliberate test-only unlocked regression, no business mutation
  }

  @Test
  void concurrentCreatesCannotExceedHundredReady() throws Exception {
    var s = scenario();
    java.util.List<Object[]> rows = new java.util.ArrayList<>();
    for (int n = 0; n < 99; n++) rows.add(new Object[] {"F" + unique(), s.day(), s.a()});
    jdbc.batchUpdate(
        "INSERT INTO"
            + " shipment(reference,day_id,destination_location_id,weight_g,priority,status,version,created_at)"
            + " VALUES (?,?,?,1,'NORMAL','READY',0,UTC_TIMESTAMP(6))",
        rows);
    jdbc.update("UPDATE planning_day SET input_revision=input_revision+99 WHERE id=?", s.day());
    long rev = days.find(s.day()).inputRevision();
    var result = race(s.day(), () -> parcel(s, s.a(), 1), () -> parcel(s, s.a(), 1));
    result.first().success();
    assertEquals(409, result.second().status());
    assertEquals(
        100,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM shipment WHERE day_id=? AND status='READY'",
            Integer.class,
            s.day()));
    assertEquals(rev + 1, days.find(s.day()).inputRevision());
  }

  @Test
  void concurrentOffersCannotExceedThirtyEnabled() throws Exception {
    var s = scenario();
    for (int n = 1; n < 29; n++) {
      Long v =
          vehicles
              .create(
                  new com.smartlogistics.fleet.dto.CreateVehicleRequest(
                      "V" + unique(), 1L, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO))
              .id();
      days.offer(
          s.day(),
          v,
          new DayRequests.Offer(
              1L,
              java.math.BigDecimal.ZERO,
              java.math.BigDecimal.ZERO,
              1L,
              days.find(s.day()).inputRevision()));
    }
    Long first =
        vehicles
            .create(
                new com.smartlogistics.fleet.dto.CreateVehicleRequest(
                    "V" + unique(), 1L, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO))
            .id();
    Long second =
        vehicles
            .create(
                new com.smartlogistics.fleet.dto.CreateVehicleRequest(
                    "V" + unique(), 1L, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO))
            .id();
    long rev = days.find(s.day()).inputRevision();
    var request =
        new DayRequests.Offer(1L, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, 1L, rev);
    var result =
        race(
            s.day(),
            () -> days.offer(s.day(), first, request),
            () -> days.offer(s.day(), second, request));
    result.first().success();
    assertEquals(409, result.second().status());
    assertEquals(
        30,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM vehicle_availability WHERE day_id=? AND enabled=TRUE",
            Integer.class,
            s.day()));
    assertEquals(rev + 1, days.find(s.day()).inputRevision());
  }

  @Test
  void parallelVehicleUpdatesShareTheOldVersionButOnlyOneCommits() throws Exception {
    var s = scenario();
    var original = vehicles.findById(s.vehicle());
    var barrier = new java.util.concurrent.CyclicBarrier(2);
    var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
    java.util.List<java.util.concurrent.Future<Object>> results = new java.util.ArrayList<>();
    try {
      for (long capacity : new long[] {1001, 1002})
        results.add(
            pool.submit(
                () -> {
                  try (var probe = new OptimisticReadProbe(s.vehicle(), barrier)) {
                    var tx =
                        new org.springframework.transaction.support.TransactionTemplate(
                            testTransactions);
                    tx.setIsolationLevel(
                        org.springframework.transaction.TransactionDefinition
                            .ISOLATION_READ_COMMITTED);
                    try {
                      return tx.execute(
                          status ->
                              vehicles.update(
                                  s.vehicle(),
                                  new com.smartlogistics.fleet.dto.UpdateVehicleRequest(
                                      original.registration(),
                                      capacity,
                                      original.fixedCost(),
                                      original.costPerKm(),
                                      original.version())));
                    } catch (
                        com.smartlogistics.fleet.exception.VehicleVersionConflictException
                            conflict) {
                      return conflict;
                    }
                  }
                }));
      Object first = results.get(0).get(20, java.util.concurrent.TimeUnit.SECONDS),
          second = results.get(1).get(20, java.util.concurrent.TimeUnit.SECONDS);
      assertEquals(
          1,
          java.util.stream.Stream.of(first, second)
              .filter(v -> v instanceof com.smartlogistics.fleet.dto.VehicleResponse)
              .count());
      assertEquals(
          1,
          java.util.stream.Stream.of(first, second)
              .filter(
                  v ->
                      v
                          instanceof
                          com.smartlogistics.fleet.exception.VehicleVersionConflictException)
              .count());
      var saved = vehicles.findById(s.vehicle());
      assertEquals(original.version() + 1, saved.version());
      assertTrue(saved.capacityG() == 1001 || saved.capacityG() == 1002);
    } finally {
      pool.shutdownNow();
    }
  }
}
