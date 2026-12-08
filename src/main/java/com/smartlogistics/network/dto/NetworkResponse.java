package com.smartlogistics.network.dto;

import com.smartlogistics.network.entity.NetworkStatus;
import java.time.Instant;
import java.util.List;

public record NetworkResponse(
    Long id,
    NetworkStatus status,
    Long depotLocationId,
    Instant createdAt,
    List<Node> nodes,
    List<Edge> edges) {
  public NetworkResponse {
    nodes = List.copyOf(nodes);
    edges = List.copyOf(edges);
  }

  public record Node(Long id, Long locationId, String code, String name) {}

  public record Edge(
      Long id, Long fromLocationId, Long toLocationId, long distanceM, long durationS) {}
}
