package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.planning.dto.*;
import org.junit.jupiter.api.Test;

class LogisticsIntegrationTest extends IntegrationSupport {
  @Test
  void generateConfirmDeliverCompletePersistsAnActualLifecycle() {
    var s = scenario();
    var shipment = parcel(s, s.a(), 500000);
    long revision = days.find(s.day()).inputRevision();
    var draft = planning.generate(s.day());
    assertEquals("DRAFT", draft.status());
    assertEquals("READY", shipments.get(shipment.id()).status());
    assertEquals(20000, draft.distanceM());
    assertEquals(new java.math.BigDecimal("1200.00"), draft.totalCost());
    var confirmed = data.confirm(draft.id(), false, "TEST");
    assertEquals("CONFIRMED", confirmed.status());
    assertEquals("SEALED", days.find(s.day()).state());
    assertEquals(revision + 1, days.find(s.day()).inputRevision());
    assertEquals("ASSIGNED", shipments.get(shipment.id()).status());
    long version = shipments.get(shipment.id()).version();
    data.confirm(draft.id(), false, "TEST");
    assertEquals(version, shipments.get(shipment.id()).version());
    var route = confirmed.routes().getFirst();
    execution.start(route.id());
    assertThrows(BusinessException.class, () -> data.cancel(draft.id()));
    execution.deliver(route.id(), route.stops().getFirst().id());
    assertEquals("DELIVERED", shipments.get(shipment.id()).status());
    var beforeRetry = shipments.get(shipment.id()).version();
    execution.deliver(route.id(), route.stops().getFirst().id());
    assertEquals(beforeRetry, shipments.get(shipment.id()).version());
    assertThrows(BusinessException.class, () -> execution.complete(route.id(), false));
    assertEquals("COMPLETED", execution.complete(route.id(), true).status());
    assertEquals("CLOSED", days.find(s.day()).state());
    execution.complete(route.id(), true);
    assertEquals("COMPLETED", data.get(draft.id()).status());
  }

  @Test
  void partialRequiresAcceptanceAndDeferredCanMoveAfterClosure() {
    var s = scenario();
    var assigned = parcel(s, s.a(), 500000);
    var deferred = parcel(s, s.b(), 1100000);
    var draft = planning.generate(s.day());
    assertThrows(BusinessException.class, () -> data.confirm(draft.id(), false, "TEST"));
    assertEquals("OPEN", days.find(s.day()).state());
    assertEquals("READY", shipments.get(assigned.id()).status());
    var confirmed = data.confirm(draft.id(), true, "TEST");
    assertEquals("DEFERRED", shipments.get(deferred.id()).status());
    var route = confirmed.routes().getFirst();
    execution.start(route.id());
    for (var stop : route.stops()) execution.deliver(route.id(), stop.id());
    execution.complete(route.id(), true);
    Long target = newDay(s.network());
    var latest = shipments.get(deferred.id());
    var moved =
        shipments.reschedule(
            deferred.id(), new ShipmentRequests.Reschedule(latest.version(), s.day(), target));
    assertEquals(deferred.id(), moved.id());
    assertEquals(target, moved.dayId());
    assertEquals("READY", moved.status());
    assertTrue(moved.version() > latest.version());
    assertEquals(
        "UNASSIGNED",
        data.get(draft.id()).outcomes().stream()
            .filter(o -> o.shipmentId().equals(deferred.id()))
            .findFirst()
            .orElseThrow()
            .outcome());
    assertEquals(
        "SHIPMENT_STALE",
        assertThrows(
                BusinessException.class,
                () ->
                    shipments.cancel(
                        deferred.id(), new ShipmentRequests.Cancel(deferred.version())))
            .getCode());
  }

  @Test
  void noAssignmentsCannotConfirmButReadyCanRescheduleAndInvalidateDraft() {
    var s = scenario();
    var parcel = parcel(s, s.a(), 1100000);
    var draft = planning.generate(s.day());
    assertTrue(draft.routes().isEmpty());
    assertThrows(BusinessException.class, () -> data.confirm(draft.id(), true, "TEST"));
    Long target = newDay(s.network());
    long sourceRevision = days.find(s.day()).inputRevision();
    shipments.reschedule(
        parcel.id(), new ShipmentRequests.Reschedule(parcel.version(), s.day(), target));
    assertEquals(sourceRevision + 1, days.find(s.day()).inputRevision());
    assertEquals(1, days.find(target).inputRevision());
    assertTrue(data.get(draft.id()).stale());
    assertThrows(BusinessException.class, () -> data.confirm(draft.id(), true, "TEST"));
  }

  @Test
  void cancelReleasesAssignmentsAndStaleDraftCannotConfirm() {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    var first = planning.generate(s.day());
    var second = planning.generate(s.day());
    data.confirm(first.id(), false, "TEST");
    data.cancel(first.id());
    assertEquals("OPEN", days.find(s.day()).state());
    assertEquals("READY", shipments.get(p.id()).status());
    assertTrue(shipments.get(p.id()).version() > p.version());
    assertThrows(BusinessException.class, () -> data.confirm(second.id(), false, "TEST"));
    assertEquals("DRAFT", planning.generate(s.day()).status());
  }

  @Test
  void revisionAndShipmentSourceAreCheckedWithoutChanges() {
    var s = scenario();
    var p = parcel(s, s.a(), 100);
    long rev = days.find(s.day()).inputRevision();
    assertThrows(BusinessException.class, () -> days.disable(s.day(), s.vehicle(), 0));
    assertEquals(rev, days.find(s.day()).inputRevision());
    Long target = newDay(s.network());
    var moved =
        shipments.reschedule(p.id(), new ShipmentRequests.Reschedule(p.version(), s.day(), target));
    assertEquals(
        "SHIPMENT_SOURCE_CHANGED",
        assertThrows(
                BusinessException.class,
                () ->
                    shipments.reschedule(
                        p.id(), new ShipmentRequests.Reschedule(moved.version(), s.day(), target)))
            .getCode());
  }

  @Test
  void snapshotChangeMakesPersistStaleAndMasterTariffDoesNotRewriteHistory() {
    var s = scenario();
    parcel(s, s.a(), 100);
    var snapshot = data.loadSnapshot(s.day());
    var result = new com.smartlogistics.planning.engine.GreedyPlanner().generate(snapshot);
    parcel(s, s.b(), 100);
    assertThrows(BusinessException.class, () -> data.persistDraft(snapshot, result));
    var saved = planning.generate(s.day());
    var vehicle = vehicles.findById(s.vehicle());
    vehicles.update(
        s.vehicle(),
        new com.smartlogistics.fleet.dto.UpdateVehicleRequest(
            vehicle.registration(),
            vehicle.capacityG(),
            new java.math.BigDecimal("9999"),
            vehicle.costPerKm(),
            vehicle.version()));
    assertEquals(saved.totalCost(), data.get(saved.id()).totalCost());
    data.confirm(saved.id(), false, "TEST");
  }

  @Test
  void publishedGraphAndWrongDepotAreProtected() {
    var s = scenario();
    var graph = networks.findById(s.network());
    assertEquals(graph, networks.publish(s.network()));
    assertThrows(
        BusinessException.class,
        () ->
            networks.updateGraph(
                s.network(),
                new com.smartlogistics.network.dto.UpdateNetworkGraphRequest(
                    java.util.List.of(s.a()), java.util.List.of())));
    Long wrong =
        networks.create(new com.smartlogistics.network.dto.CreateNetworkRequest(s.a())).id();
    networks.updateGraph(
        wrong,
        new com.smartlogistics.network.dto.UpdateNetworkGraphRequest(
            java.util.List.of(s.a(), s.b()), java.util.List.of()));
    assertEquals(
        "DEPOT_MISMATCH",
        assertThrows(BusinessException.class, () -> networks.publish(wrong)).getCode());
    assertEquals(
        com.smartlogistics.network.entity.NetworkStatus.DRAFT, networks.findById(wrong).status());
  }
}
