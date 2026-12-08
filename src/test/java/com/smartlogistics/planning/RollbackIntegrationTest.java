package com.smartlogistics.planning;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartlogistics.network.dto.*;
import com.smartlogistics.network.repository.RoadEdgeRepository;
import com.smartlogistics.planning.repository.ShipmentRepository;
import jakarta.persistence.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class RollbackIntegrationTest extends IntegrationSupport {
  @MockitoSpyBean ShipmentRepository shipmentRepository;
  @MockitoSpyBean RoadEdgeRepository edgeRepository;
  @PersistenceContext EntityManager entityManager;

  @Test
  void confirmFailureAfterActualFlushRollsBackAllBusinessWrites() {
    var s = scenario();
    var parcel = parcel(s, s.a(), 100);
    var draft = planning.generate(s.day());
    long revision = days.find(s.day()).inputRevision();
    doAnswer(
            call -> {
              entityManager.flush();
              throw new IllegalStateException("Injected after real SQL flush");
            })
        .when(shipmentRepository)
        .flush();
    assertThrows(IllegalStateException.class, () -> data.confirm(draft.id(), false, "TEST"));
    assertEquals("OPEN", days.find(s.day()).state());
    assertNull(days.find(s.day()).activePlanId());
    assertEquals(revision, days.find(s.day()).inputRevision());
    assertEquals("READY", shipments.get(parcel.id()).status());
    assertEquals(parcel.version(), shipments.get(parcel.id()).version());
    assertEquals("DRAFT", data.get(draft.id()).status());
  }

  @Test
  void graphFailureAfterActualDeleteAndInsertRestoresThePreviousGraph() {
    var s = scenario();
    Long depot = jdbc.queryForObject("SELECT id FROM location WHERE code='DEPOT'", Long.class);
    Long network = networks.create(new CreateNetworkRequest(depot)).id();
    networks.updateGraph(
        network,
        new UpdateNetworkGraphRequest(
            List.of(depot, s.a()), List.of(new RoadEdgeRequest(depot, s.a(), 100L, 10L))));
    var previous = networks.findById(network);
    doAnswer(
            call -> {
              entityManager.flush();
              throw new IllegalStateException("Injected after graph SQL flush");
            })
        .when(edgeRepository)
        .flush();
    assertThrows(
        IllegalStateException.class,
        () ->
            networks.updateGraph(
                network,
                new UpdateNetworkGraphRequest(
                    List.of(depot, s.b()), List.of(new RoadEdgeRequest(depot, s.b(), 200L, 20L)))));
    assertEquals(previous, networks.findById(network));
  }

  @Test
  void partialConfirmFailureAfterFlushRestoresAllAssignedAndDeferredCandidates() {
    var s = scenario();
    var a = parcel(s, s.a(), 100);
    var b = parcel(s, s.b(), 100);
    var deferred = parcel(s, s.b(), 1100000);
    var plan = planning.generate(s.day());
    var before = days.find(s.day());
    doAnswer(
            call -> {
              entityManager.flush();
              throw new IllegalStateException("Injected after partial SQL flush");
            })
        .when(shipmentRepository)
        .flush();
    assertThrows(IllegalStateException.class, () -> data.confirm(plan.id(), true, "TEST"));
    assertEquals(before, days.find(s.day()));
    assertEquals(a, shipments.get(a.id()));
    assertEquals(b, shipments.get(b.id()));
    assertEquals(deferred, shipments.get(deferred.id()));
    assertEquals("DRAFT", data.get(plan.id()).status());
  }
}
