package com.smartlogistics.network;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.network.dto.*;
import com.smartlogistics.network.entity.*;
import com.smartlogistics.network.repository.*;
import com.smartlogistics.network.service.RoadNetworkService;
import jakarta.validation.*;
import java.util.*;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class NetworkBoundaryTest {
  @Test
  void invalidGraphReferencesPairsAndMetricsCannotReachDeletion() {
    var networks = mock(RoadNetworkVersionRepository.class);
    var locations = mock(LocationRepository.class);
    var nodes = mock(NetworkNodeRepository.class);
    var edges = mock(RoadEdgeRepository.class);
    var depot = mock(Location.class);
    when(depot.getId()).thenReturn(1L);
    var destination = mock(Location.class);
    when(destination.getId()).thenReturn(2L);
    when(networks.findByIdForUpdate(9L)).thenReturn(Optional.of(new RoadNetworkVersion(depot)));
    when(locations.findAllById(any()))
        .thenAnswer(
            call -> {
              List<Location> found = new ArrayList<>();
              for (Object id : (Iterable<?>) call.getArgument(0)) {
                if (id.equals(1L)) found.add(depot);
                if (id.equals(2L)) found.add(destination);
              }
              return found;
            });
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      var service =
          new RoadNetworkService(networks, locations, nodes, edges, factory.getValidator());
      List<UpdateNetworkGraphRequest> invalid =
          List.of(
              new UpdateNetworkGraphRequest(List.of(1L, 99L), List.of()),
              new UpdateNetworkGraphRequest(
                  List.of(1L, 2L), List.of(new RoadEdgeRequest(1L, 99L, 1L, 1L))),
              new UpdateNetworkGraphRequest(
                  List.of(1L, 2L), List.of(new RoadEdgeRequest(1L, 1L, 1L, 1L))),
              new UpdateNetworkGraphRequest(
                  List.of(1L, 2L),
                  List.of(
                      new RoadEdgeRequest(1L, 2L, 1L, 1L), new RoadEdgeRequest(1L, 2L, 2L, 2L))),
              new UpdateNetworkGraphRequest(
                  List.of(1L, 2L), List.of(new RoadEdgeRequest(1L, 2L, 0L, 1L))),
              new UpdateNetworkGraphRequest(
                  List.of(1L, 2L), List.of(new RoadEdgeRequest(1L, 2L, 10000001L, 1L))),
              new UpdateNetworkGraphRequest(
                  List.of(1L, 2L), List.of(new RoadEdgeRequest(1L, 2L, 1L, 86401L))),
              new UpdateNetworkGraphRequest(
                  List.of(1L, 2L), List.of(new RoadEdgeRequest(1L, 2L, 1L, 0L))));
      for (var request : invalid)
        assertEquals(
            400,
            assertThrows(BusinessException.class, () -> service.updateGraph(9L, request))
                .getStatus());
      verifyNoInteractions(nodes, edges);
    }
  }

  @Test
  void graphCollectionAndUnitBoundsAreExact() {
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      Validator validator = factory.getValidator();
      List<Long> thousand = LongStream.rangeClosed(1, 1000).boxed().toList();
      List<RoadEdgeRequest> fiveThousand = new ArrayList<>();
      for (long from = 1; from <= 1000 && fiveThousand.size() < 5000; from++)
        for (long to = 1; to <= 1000 && fiveThousand.size() < 5000; to++)
          if (from != to) fiveThousand.add(new RoadEdgeRequest(from, to, 10000000L, 86400L));
      assertTrue(
          validator.validate(new UpdateNetworkGraphRequest(thousand, fiveThousand)).isEmpty());
      var tooManyNodes = new ArrayList<>(thousand);
      tooManyNodes.add(1001L);
      assertFalse(
          validator.validate(new UpdateNetworkGraphRequest(tooManyNodes, fiveThousand)).isEmpty());
      var tooManyEdges = new ArrayList<>(fiveThousand);
      tooManyEdges.add(new RoadEdgeRequest(1000L, 999L, 1L, 1L));
      assertFalse(
          validator.validate(new UpdateNetworkGraphRequest(thousand, tooManyEdges)).isEmpty());
      assertTrue(validator.validate(new RoadEdgeRequest(1L, 2L, 1L, 1L)).isEmpty());
      for (long value : new long[] {-1, 0, 10000001})
        assertFalse(validator.validate(new RoadEdgeRequest(1L, 2L, value, 1L)).isEmpty());
    }
  }
}
