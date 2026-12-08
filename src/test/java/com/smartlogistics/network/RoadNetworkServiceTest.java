package com.smartlogistics.network;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.network.dto.*;
import com.smartlogistics.network.entity.*;
import com.smartlogistics.network.repository.*;
import com.smartlogistics.network.service.RoadNetworkService;
import jakarta.validation.Validation;
import java.util.*;
import org.junit.jupiter.api.*;

class RoadNetworkServiceTest {
  @Test
  void duplicateLocationsAreRejectedBeforeDeletion() {
    var networks = mock(RoadNetworkVersionRepository.class);
    var locations = mock(LocationRepository.class);
    var nodes = mock(NetworkNodeRepository.class);
    var edges = mock(RoadEdgeRepository.class);
    when(networks.findByIdForUpdate(1L))
        .thenReturn(Optional.of(new RoadNetworkVersion(new Location("DEPOT", "D", true))));
    try (var factory = Validation.buildDefaultValidatorFactory()) {
      var service =
          new RoadNetworkService(networks, locations, nodes, edges, factory.getValidator());
      assertThrows(
          BusinessException.class,
          () -> service.updateGraph(1L, new UpdateNetworkGraphRequest(List.of(1L, 1L), List.of())));
      verifyNoInteractions(nodes, edges);
    }
  }

  @Test
  void publishedGraphCannotBeReplaced() {
    var networks = mock(RoadNetworkVersionRepository.class);
    var locations = mock(LocationRepository.class);
    var nodes = mock(NetworkNodeRepository.class);
    var edges = mock(RoadEdgeRepository.class);
    var network = new RoadNetworkVersion(new Location("DEPOT", "D", true));
    network.publish();
    when(networks.findByIdForUpdate(1L)).thenReturn(Optional.of(network));
    var service =
        new RoadNetworkService(
            networks, locations, nodes, edges, mock(jakarta.validation.Validator.class));
    assertEquals(
        "NETWORK_NOT_DRAFT",
        assertThrows(
                BusinessException.class,
                () ->
                    service.updateGraph(1L, new UpdateNetworkGraphRequest(List.of(1L), List.of())))
            .getCode());
    verifyNoInteractions(nodes, edges);
  }
}
