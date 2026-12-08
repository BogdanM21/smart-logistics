package com.smartlogistics.planning.service;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.network.entity.NetworkStatus;
import com.smartlogistics.network.repository.*;
import com.smartlogistics.planning.engine.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class GraphService {
  private final RoadNetworkVersionRepository networks;
  private final NetworkNodeRepository nodes;
  private final RoadEdgeRepository edges;

  public GraphService(
      RoadNetworkVersionRepository networks,
      NetworkNodeRepository nodes,
      RoadEdgeRepository edges) {
    this.networks = networks;
    this.nodes = nodes;
    this.edges = edges;
  }

  public PlanningModel.Graph load(Long id) {
    var network = networks.findById(id).orElseThrow(() -> BusinessException.missing("Network"));
    if (network.getStatus() != NetworkStatus.PUBLISHED)
      throw BusinessException.conflict(
          "NETWORK_NOT_PUBLISHED", "Routing requires a published network");
    return new PlanningModel.Graph(
        id,
        network.getDepotLocation().getId(),
        nodes.findAllByNetworkVersion_Id(id).stream()
            .map(n -> n.getLocation().getId())
            .collect(Collectors.toSet()),
        edges.findAllByNetworkVersion_Id(id).stream()
            .sorted(
                java.util.Comparator.comparing(com.smartlogistics.network.entity.RoadEdge::getId))
            .map(
                e ->
                    new PlanningModel.Edge(
                        e.getId(),
                        e.getFromNode().getLocation().getId(),
                        e.getToNode().getLocation().getId(),
                        e.getDistanceM(),
                        e.getDurationS()))
            .toList());
  }

  public PlanningModel.Path shortestPath(Long networkId, Long from, Long to) {
    var graph = load(networkId);
    if (!graph.nodes().contains(from) || !graph.nodes().contains(to))
      throw BusinessException.invalid("Unknown path endpoint");
    return new Dijkstra(graph).path(from, to);
  }
}
