package com.smartlogistics.network.service;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.network.dto.*;
import com.smartlogistics.network.entity.*;
import com.smartlogistics.network.exception.*;
import com.smartlogistics.network.repository.*;
import jakarta.validation.Validator;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RoadNetworkService {
  private final RoadNetworkVersionRepository networks;
  private final LocationRepository locations;
  private final NetworkNodeRepository nodes;
  private final RoadEdgeRepository edges;
  private final Validator validator;

  public RoadNetworkService(
      RoadNetworkVersionRepository networks,
      LocationRepository locations,
      NetworkNodeRepository nodes,
      RoadEdgeRepository edges,
      Validator validator) {
    this.networks = networks;
    this.locations = locations;
    this.nodes = nodes;
    this.edges = edges;
    this.validator = validator;
  }

  @Transactional(readOnly = true)
  public NetworkResponse findById(Long id) {
    return response(find(id));
  }

  public NetworkResponse create(CreateNetworkRequest request) {
    Location depot =
        locations
            .findById(request.depotLocationId())
            .orElseThrow(() -> new LocationNotFoundException("Location not found"));
    return response(networks.save(new RoadNetworkVersion(depot)));
  }

  public NetworkResponse updateGraph(Long id, UpdateNetworkGraphRequest request) {
    RoadNetworkVersion network = locked(id);
    draft(network);
    if (!validator.validate(request).isEmpty())
      throw BusinessException.invalid("Invalid graph fields or limits");
    if (new HashSet<>(request.locationIds()).size() != request.locationIds().size())
      throw BusinessException.invalid("Duplicate location");
    Map<Long, Location> members =
        locations.findAllById(request.locationIds()).stream()
            .collect(Collectors.toMap(Location::getId, Function.identity()));
    if (members.size() != request.locationIds().size())
      throw BusinessException.invalid("Unknown location");
    record Pair(long from, long to) {}
    Set<Pair> pairs = new HashSet<>();
    for (RoadEdgeRequest edge : request.edges()) {
      if (!members.containsKey(edge.fromLocationId())
          || !members.containsKey(edge.toLocationId())
          || edge.fromLocationId().equals(edge.toLocationId())
          || !pairs.add(new Pair(edge.fromLocationId(), edge.toLocationId())))
        throw BusinessException.invalid("Invalid or duplicate directed edge");
    }
    // Do not load old child entities before these bulk deletes.
    edges.deleteByNetworkVersionId(id);
    nodes.deleteByNetworkVersionId(id);
    Map<Long, NetworkNode> created = new HashMap<>();
    request.locationIds().stream()
        .sorted()
        .forEach(
            locationId ->
                created.put(
                    locationId, nodes.save(new NetworkNode(network, members.get(locationId)))));
    nodes.flush();
    for (RoadEdgeRequest edge : request.edges())
      edges.save(
          new RoadEdge(
              network,
              created.get(edge.fromLocationId()),
              created.get(edge.toLocationId()),
              edge.distanceM(),
              edge.durationS()));
    edges.flush();
    return response(network);
  }

  public NetworkResponse publish(Long id) {
    RoadNetworkVersion network = locked(id);
    if (network.getStatus() == NetworkStatus.PUBLISHED) return response(network); // idempotent
    Location depot =
        locations
            .findByCode("DEPOT")
            .orElseThrow(() -> new IllegalStateException("System depot seed missing"));
    if (!depot.getId().equals(network.getDepotLocation().getId()))
      throw BusinessException.conflict("DEPOT_MISMATCH", "Network must use the system depot");
    List<NetworkNode> members = nodes.findAllByNetworkVersion_Id(id);
    if (members.isEmpty()
        || members.size() > 1000
        || members.stream().noneMatch(n -> n.getLocation().getId().equals(depot.getId())))
      throw BusinessException.invalid("Graph must contain the system depot");
    Set<Long> memberIds = members.stream().map(NetworkNode::getId).collect(Collectors.toSet());
    List<RoadEdge> links = edges.findAllByNetworkVersion_Id(id);
    if (links.size() > 5000) throw BusinessException.invalid("Too many edges");
    for (RoadEdge e : links)
      if (!memberIds.contains(e.getFromNode().getId())
          || !memberIds.contains(e.getToNode().getId())
          || e.getFromNode().getId().equals(e.getToNode().getId())
          || e.getDistanceM() <= 0
          || e.getDistanceM() > 10_000_000
          || e.getDurationS() <= 0
          || e.getDurationS() > 86_400) throw BusinessException.invalid("Invalid graph edge");
    members.forEach(NetworkNode::snapshot);
    network.publish();
    networks.flush();
    return response(network);
  }

  private RoadNetworkVersion find(Long id) {
    return networks
        .findById(id)
        .orElseThrow(() -> new NetworkNotFoundException("Network not found"));
  }

  private RoadNetworkVersion locked(Long id) {
    return networks
        .findByIdForUpdate(id)
        .orElseThrow(() -> new NetworkNotFoundException("Network not found"));
  }

  private void draft(RoadNetworkVersion network) {
    if (network.getStatus() != NetworkStatus.DRAFT)
      throw BusinessException.conflict("NETWORK_NOT_DRAFT", "Published networks are immutable");
  }

  private NetworkResponse response(RoadNetworkVersion network) {
    boolean published = network.getStatus() == NetworkStatus.PUBLISHED;
    var memberDtos =
        nodes.findAllByNetworkVersion_Id(network.getId()).stream()
            .sorted(Comparator.comparing(n -> n.getLocation().getId()))
            .map(
                n ->
                    new NetworkResponse.Node(
                        n.getId(),
                        n.getLocation().getId(),
                        published ? n.getLocationCodeSnapshot() : n.getLocation().getCode(),
                        published ? n.getLocationNameSnapshot() : n.getLocation().getName()))
            .toList();
    var edgeDtos =
        edges.findAllByNetworkVersion_Id(network.getId()).stream()
            .sorted(Comparator.comparing(RoadEdge::getId))
            .map(
                e ->
                    new NetworkResponse.Edge(
                        e.getId(),
                        e.getFromNode().getLocation().getId(),
                        e.getToNode().getLocation().getId(),
                        e.getDistanceM(),
                        e.getDurationS()))
            .toList();
    return new NetworkResponse(
        network.getId(),
        network.getStatus(),
        network.getDepotLocation().getId(),
        network.getCreatedAt(),
        memberDtos,
        edgeDtos);
  }
}
