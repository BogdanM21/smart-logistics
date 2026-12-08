package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.fleet.dto.CreateVehicleRequest;
import com.smartlogistics.network.dto.*;
import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.entity.Priority;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class BusinessBoundaryIntegrationTest extends IntegrationSupport {
  @Test
  void sealedDayRejectsAllInputWritesAndSourceTransferWithoutAnyRevisionChange() {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var plan = data.confirm(planning.generate(s.day()).id(), false, "TEST");
    Long target = newDay(s.network());
    var current = shipments.get(p.id());
    var before = days.find(s.day());
    var targetBefore = days.find(target);
    List<Runnable> commands =
        List.of(
            () -> parcel(s, s.a(), 1),
            () ->
                shipments.edit(
                    p.id(),
                    new ShipmentRequests.Edit(
                        p.reference(), s.b(), 200L, Priority.HIGH, current.version())),
            () -> shipments.cancel(p.id(), new ShipmentRequests.Cancel(current.version())),
            () -> days.disable(s.day(), s.vehicle(), before.inputRevision()),
            () ->
                days.offer(
                    s.day(),
                    s.vehicle(),
                    new DayRequests.Offer(
                        1L, BigDecimal.ZERO, BigDecimal.ZERO, 1L, before.inputRevision())),
            () ->
                shipments.reschedule(
                    p.id(), new ShipmentRequests.Reschedule(current.version(), s.day(), target)));
    for (Runnable command : commands) {
      assertEquals(409, assertThrows(BusinessException.class, command::run).getStatus());
      assertEquals(before, days.find(s.day()));
      assertEquals(targetBefore, days.find(target));
      assertEquals(current, shipments.get(p.id()));
    }
    assertEquals("CONFIRMED", data.get(plan.id()).status());
  }

  @Test
  void invalidTargetsAndFullTargetDoNotChangeEitherDayOrShipment() {
    var earlier = scenario();
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    Long sealed = newDay(s.network());
    days.offer(
        sealed,
        s.vehicle(),
        new DayRequests.Offer(1000000L, BigDecimal.ZERO, BigDecimal.ONE, 28800L, 0L));
    shipments.create(
        new ShipmentRequests.Create("S" + unique(), sealed, s.a(), 1L, Priority.NORMAL));
    data.confirm(planning.generate(sealed).id(), false, "TEST");
    Long depot = jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class);
    Long network = networks.create(new CreateNetworkRequest(depot)).id();
    networks.updateGraph(network, new UpdateNetworkGraphRequest(List.of(depot), List.of()));
    networks.publish(network);
    Long missingDestination = newDay(network);
    Long full = newDay(s.network());
    fillReady(full, s.a(), 100);
    for (Long target : List.of(s.day(), earlier.day(), sealed, missingDestination, full)) {
      var before = days.find(s.day());
      var targetBefore = days.find(target);
      assertEquals(
          409,
          assertThrows(
                  BusinessException.class,
                  () ->
                      shipments.reschedule(
                          p.id(), new ShipmentRequests.Reschedule(p.version(), s.day(), target)))
              .getStatus());
      assertEquals(before, days.find(s.day()));
      assertEquals(targetBefore, days.find(target));
      assertEquals(p, shipments.get(p.id()));
    }
  }

  @Test
  void cancelledShipmentCannotTransferAndNoVehiclesDoesNotRequireEmptyConfirmation() {
    var s = scenario();
    var cancelled = parcel(s, s.a(), 1);
    var last = shipments.cancel(cancelled.id(), new ShipmentRequests.Cancel(cancelled.version()));
    Long target = newDay(s.network());
    assertThrows(
        BusinessException.class,
        () ->
            shipments.reschedule(
                last.id(), new ShipmentRequests.Reschedule(last.version(), s.day(), target)));
    days.disable(s.day(), s.vehicle(), days.find(s.day()).inputRevision());
    var ready = parcel(s, s.a(), 10);
    var empty = planning.generate(s.day());
    assertTrue(empty.routes().isEmpty());
    assertEquals("NO_AVAILABLE_VEHICLE", empty.outcomes().getFirst().reason());
    assertThrows(BusinessException.class, () -> data.confirm(empty.id(), true, "TEST"));
    var old = empty.outcomes();
    long sourceRev = days.find(s.day()).inputRevision();
    shipments.reschedule(
        ready.id(), new ShipmentRequests.Reschedule(ready.version(), s.day(), target));
    assertEquals(sourceRev + 1, days.find(s.day()).inputRevision());
    assertEquals(1, days.find(target).inputRevision());
    assertEquals(old, data.get(empty.id()).outcomes());
  }

  @Test
  void partialCancelAndLifecycleVersionIncrementsAreExact() {
    var s = scenario();
    var a = parcel(s, s.a(), 100);
    var b = parcel(s, s.b(), 1100000);
    var draft = planning.generate(s.day());
    long revision = days.find(s.day()).inputRevision();
    data.confirm(draft.id(), true, "TEST");
    assertEquals(revision + 1, days.find(s.day()).inputRevision());
    assertEquals(a.version() + 1, shipments.get(a.id()).version());
    assertEquals(b.version() + 1, shipments.get(b.id()).version());
    data.confirm(draft.id(), true, "TEST");
    assertEquals(a.version() + 1, shipments.get(a.id()).version());
    data.cancel(draft.id());
    assertEquals(revision + 2, days.find(s.day()).inputRevision());
    assertEquals(a.version() + 2, shipments.get(a.id()).version());
    assertEquals(b.version() + 2, shipments.get(b.id()).version());
    assertEquals("READY", shipments.get(a.id()).status());
    assertEquals("READY", shipments.get(b.id()).status());
    var plan = data.confirm(planning.generate(s.day()).id(), true, "TEST");
    var route = plan.routes().getFirst();
    execution.start(route.id());
    execution.deliver(route.id(), route.stops().getFirst().id());
    assertEquals(a.version() + 4, shipments.get(a.id()).version());
    execution.deliver(route.id(), route.stops().getFirst().id());
    assertEquals(a.version() + 4, shipments.get(a.id()).version());
    execution.complete(route.id(), true);
    execution.complete(route.id(), true);
    assertEquals(b.version() + 3, shipments.get(b.id()).version());
    Long invalidTarget = newDay(s.network());
    var delivered = shipments.get(a.id());
    var closed = days.find(s.day());
    var targetBefore = days.find(invalidTarget);
    assertThrows(
        BusinessException.class,
        () ->
            shipments.reschedule(
                a.id(),
                new ShipmentRequests.Reschedule(delivered.version(), s.day(), invalidTarget)));
    assertEquals(delivered, shipments.get(a.id()));
    assertEquals(closed, days.find(s.day()));
    assertEquals(targetBefore, days.find(invalidTarget));
    Long target = newDay(s.network());
    var previous = shipments.get(b.id());
    shipments.reschedule(
        b.id(), new ShipmentRequests.Reschedule(previous.version(), s.day(), target));
    assertEquals(previous.version() + 1, shipments.get(b.id()).version());
    assertEquals(revision + 4, days.find(s.day()).inputRevision());
    assertEquals(1, days.find(target).inputRevision());
  }

  @Test
  void nextStopAndPendingCompletionAreEnforcedOnMultiStopRoute() {
    var s = scenario();
    var a = parcel(s, s.a(), 100);
    var b = parcel(s, s.b(), 100);
    var plan = data.confirm(planning.generate(s.day()).id(), false, "TEST");
    var route = plan.routes().getFirst();
    assertEquals(2, route.stops().size());
    execution.start(route.id());
    var beforeA = shipments.get(a.id());
    var beforeB = shipments.get(b.id());
    var day = days.find(s.day());
    assertThrows(
        BusinessException.class, () -> execution.deliver(route.id(), route.stops().get(1).id()));
    assertThrows(BusinessException.class, () -> execution.complete(route.id(), true));
    assertEquals(beforeA, shipments.get(a.id()));
    assertEquals(beforeB, shipments.get(b.id()));
    assertEquals(day, days.find(s.day()));
  }

  @Test
  void sharedStopDeliveryAndLastRouteCloseAreAtomic() {
    var s = scenario();
    days.offer(
        s.day(),
        s.vehicle(),
        new DayRequests.Offer(
            500L, BigDecimal.ZERO, BigDecimal.ONE, 28800L, days.find(s.day()).inputRevision()));
    Long other =
        vehicles
            .create(new CreateVehicleRequest("V" + unique(), 500L, BigDecimal.ZERO, BigDecimal.ONE))
            .id();
    days.offer(
        s.day(),
        other,
        new DayRequests.Offer(
            500L, BigDecimal.ZERO, BigDecimal.ONE, 28800L, days.find(s.day()).inputRevision()));
    var a = parcel(s, s.a(), 200);
    var same = parcel(s, s.a(), 200);
    parcel(s, s.b(), 400);
    var plan = data.confirm(planning.generate(s.day()).id(), false, "TEST");
    assertEquals(2, plan.routes().size());
    for (int i = 0; i < plan.routes().size(); i++) {
      var route = plan.routes().get(i);
      execution.start(route.id());
      for (var stop : route.stops()) execution.deliver(route.id(), stop.id());
      execution.complete(route.id(), true);
      assertEquals(i == 0 ? "SEALED" : "CLOSED", days.find(s.day()).state());
    }
    assertEquals("DELIVERED", shipments.get(a.id()).status());
    assertEquals("DELIVERED", shipments.get(same.id()).status());
    assertEquals(a.version() + 2, shipments.get(a.id()).version());
    assertEquals(same.version() + 2, shipments.get(same.id()).version());
  }

  @Test
  void draftHistorySurvivesOfferDisableShipmentEditAndReschedule() {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var plan = planning.generate(s.day());
    var edited =
        shipments.edit(
            p.id(),
            new ShipmentRequests.Edit("E" + unique(), s.b(), 200L, Priority.HIGH, p.version()));
    days.disable(s.day(), s.vehicle(), days.find(s.day()).inputRevision());
    Long target = newDay(s.network());
    shipments.reschedule(
        p.id(), new ShipmentRequests.Reschedule(edited.version(), s.day(), target));
    var saved = data.get(plan.id());
    assertEquals(plan.routes(), saved.routes());
    assertEquals(plan.outcomes(), saved.outcomes());
    assertEquals(plan.totalCost(), saved.totalCost());
    assertTrue(saved.stale());
    assertThrows(BusinessException.class, () -> data.confirm(plan.id(), false, "TEST"));
  }

  @Test
  void hundredReadyAndThirtyEnabledLimitsAreExact() {
    var s = scenario();
    fillReady(s.day(), s.a(), 99);
    var last = parcel(s, s.a(), 1);
    var before = days.find(s.day());
    assertThrows(BusinessException.class, () -> parcel(s, s.a(), 1));
    assertEquals(before, days.find(s.day()));
    assertEquals(
        100,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM shipment WHERE day_id=? AND status='READY'",
            Integer.class,
            s.day()));
    for (int i = 1; i < 30; i++) {
      Long v =
          vehicles
              .create(
                  new CreateVehicleRequest("V" + unique(), 1L, BigDecimal.ZERO, BigDecimal.ZERO))
              .id();
      days.offer(
          s.day(),
          v,
          new DayRequests.Offer(
              1L, BigDecimal.ZERO, BigDecimal.ZERO, 1L, days.find(s.day()).inputRevision()));
    }
    Long excess =
        vehicles
            .create(new CreateVehicleRequest("V" + unique(), 1L, BigDecimal.ZERO, BigDecimal.ZERO))
            .id();
    var after = days.find(s.day());
    assertThrows(
        BusinessException.class,
        () ->
            days.offer(
                s.day(),
                excess,
                new DayRequests.Offer(
                    1L, BigDecimal.ZERO, BigDecimal.ZERO, 1L, after.inputRevision())));
    assertEquals(after, days.find(s.day()));
    assertEquals(
        30,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM vehicle_availability WHERE day_id=? AND enabled=TRUE",
            Integer.class,
            s.day()));
    assertEquals(last, shipments.get(last.id()));
  }

  void fillReady(Long day, Long destination, int count) {
    List<Object[]> batch = new ArrayList<>();
    for (int i = 0; i < count; i++) batch.add(new Object[] {"F" + unique(), day, destination});
    jdbc.batchUpdate(
        "INSERT INTO"
            + " shipment(reference,day_id,destination_location_id,weight_g,priority,status,version,created_at)"
            + " VALUES (?,?,?,1,'NORMAL','READY',0,UTC_TIMESTAMP(6))",
        batch);
    jdbc.update("UPDATE planning_day SET input_revision=input_revision+? WHERE id=?", count, day);
  }
}
