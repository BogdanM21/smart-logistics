package com.smartlogistics.planning.service;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.network.entity.NetworkNode;
import com.smartlogistics.network.repository.*;
import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.engine.*;
import com.smartlogistics.planning.entity.*;
import com.smartlogistics.planning.repository.*;
import java.math.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class PlanningDataService {
  private final DayService days;
  private final GraphService graphs;
  private final PlanningParameters parameters;
  private final ShipmentRepository shipments;
  private final VehicleAvailabilityRepository offers;
  private final TransportPlanRepository plans;
  private final RouteRepository routes;
  private final RouteStopRepository stops;
  private final RouteLegRepository legs;
  private final RouteLegEdgeRepository legEdges;
  private final PlanShipmentRepository outcomes;
  private final NetworkNodeRepository nodes;
  private final RoadEdgeRepository edges;
  private final PlanValidator validator;

  public PlanningDataService(
      DayService days,
      GraphService graphs,
      PlanningParameters parameters,
      ShipmentRepository shipments,
      VehicleAvailabilityRepository offers,
      TransportPlanRepository plans,
      RouteRepository routes,
      RouteStopRepository stops,
      RouteLegRepository legs,
      RouteLegEdgeRepository legEdges,
      PlanShipmentRepository outcomes,
      NetworkNodeRepository nodes,
      RoadEdgeRepository edges,
      PlanValidator validator) {
    this.days = days;
    this.graphs = graphs;
    this.parameters = parameters;
    this.shipments = shipments;
    this.offers = offers;
    this.plans = plans;
    this.routes = routes;
    this.stops = stops;
    this.legs = legs;
    this.legEdges = legEdges;
    this.outcomes = outcomes;
    this.nodes = nodes;
    this.edges = edges;
    this.validator = validator;
  }

  public PlanningModel.Input loadSnapshot(Long dayId) {
    PlanningDay day = days.lock(dayId);
    DayService.open(day);
    return input(day, parameters.getServiceTimeS());
  }

  public PlanResponse persistDraft(PlanningModel.Input snapshot, PlanningModel.Result result) {
    PlanningDay day = days.lock(snapshot.dayId());
    DayService.open(day);
    DayService.revision(day, snapshot.inputRevision());
    if (!day.getNetwork().getId().equals(snapshot.graph().networkId()))
      throw BusinessException.conflict("PLAN_STALE", "Network changed");
    PlanningModel.Input current = input(day, snapshot.serviceTimeS());
    if (!current.equals(snapshot))
      throw BusinessException.conflict("PLAN_STALE", "Planning inputs changed");
    validator.validate(current, result);
    TransportPlan plan =
        plans.saveAndFlush(
            new TransportPlan(
                day,
                GreedyPlanner.VERSION,
                snapshot.serviceTimeS(),
                result.distanceM(),
                result.totalCost()));
    var availability =
        offers.findAllByDay_IdAndEnabledTrueOrderById(day.getId()).stream()
            .collect(Collectors.toMap(VehicleAvailability::getId, Function.identity()));
    var graphNodes =
        nodes.findAllByNetworkVersion_Id(day.getNetwork().getId()).stream()
            .collect(Collectors.toMap(n -> n.getLocation().getId(), Function.identity()));
    var graphEdges =
        edges.findAllByNetworkVersion_Id(day.getNetwork().getId()).stream()
            .collect(
                Collectors.toMap(
                    com.smartlogistics.network.entity.RoadEdge::getId, Function.identity()));
    record StopKey(long availability, long location) {}
    Map<StopKey, RouteStop> savedStops = new HashMap<>();
    for (PlanningModel.Route computed : result.routes()) {
      Route route =
          routes.save(
              new Route(
                  plan,
                  availability.get(computed.availabilityId()),
                  computed.weightG(),
                  computed.distanceM(),
                  computed.durationS(),
                  computed.cost()));
      int sequence = 0;
      for (long locationId : computed.stops()) {
        NetworkNode node = graphNodes.get(locationId);
        RouteStop stop =
            stops.save(
                new RouteStop(
                    route,
                    node.getLocation(),
                    sequence++,
                    node.getLocationCodeSnapshot(),
                    node.getLocationNameSnapshot()));
        savedStops.put(new StopKey(computed.availabilityId(), locationId), stop);
      }
      sequence = 0;
      for (PlanningModel.Leg computedLeg : computed.legs()) {
        RouteLeg leg =
            legs.save(
                new RouteLeg(
                    route,
                    sequence++,
                    graphNodes.get(computedLeg.from()),
                    graphNodes.get(computedLeg.to()),
                    computedLeg.distanceM(),
                    computedLeg.durationS()));
        int edgeSequence = 0;
        for (long edgeId : computedLeg.edgeIds())
          legEdges.save(new RouteLegEdge(leg, edgeSequence++, graphEdges.get(edgeId)));
      }
    }
    Map<Long, Shipment> ready =
        shipments.findAllByDay_IdAndStatusOrderById(day.getId(), ShipmentStatus.READY).stream()
            .collect(Collectors.toMap(Shipment::getId, Function.identity()));
    for (PlanningModel.Outcome outcome : result.outcomes()) {
      Shipment shipment = ready.get(outcome.shipmentId());
      NetworkNode node = graphNodes.get(shipment.getDestination().getId());
      RouteStop stop =
          outcome.availabilityId() == null
              ? null
              : savedStops.get(new StopKey(outcome.availabilityId(), outcome.destinationId()));
      outcomes.save(
          new PlanShipment(
              plan,
              shipment,
              stop,
              outcome.reason() == null ? null : outcome.reason().name(),
              node.getLocationCodeSnapshot(),
              node.getLocationNameSnapshot()));
    }
    plans.flush();
    return view(plan);
  }

  public PlanResponse confirm(Long id, boolean acceptPartial, String actor) {
    PlanningDay day = lockPlanDay(id);
    TransportPlan plan = find(id);
    if (Objects.equals(day.getActivePlanId(), id)
        && Set.of(PlanStatus.CONFIRMED, PlanStatus.IN_PROGRESS, PlanStatus.COMPLETED)
            .contains(plan.getStatus())) return view(plan);
    DayService.open(day);
    if (day.getActivePlanId() != null || plan.getStatus() != PlanStatus.DRAFT)
      throw BusinessException.conflict("PLAN_NOT_DRAFT", "Plan is not a confirmable draft");
    if (plan.getInputRevision() != day.getInputRevision())
      throw BusinessException.conflict("PLAN_STALE", "Planning inputs changed");
    if (!plan.getNetwork().getId().equals(day.getNetwork().getId()))
      throw new IllegalStateException("Plan network mismatch");
    if (!GreedyPlanner.VERSION.equals(plan.getAlgorithmVersion()))
      throw new IllegalStateException("Unknown planning algorithm version");
    PlanningModel.Input current = input(day, plan.getServiceTimeS());
    PlanningModel.Result stored = storedResult(plan, current);
    validator.validate(current, stored);
    if (stored.routes().isEmpty())
      throw BusinessException.conflict("EMPTY_PLAN", "Cannot confirm a plan without assignments");
    if (!acceptPartial && stored.outcomes().stream().anyMatch(o -> o.availabilityId() == null))
      throw BusinessException.conflict(
          "PARTIAL_PLAN_NOT_ACCEPTED", "Explicit partial-plan acceptance required");
    for (PlanShipment outcome : outcomes.findAllByPlan_IdOrderById(id))
      outcome
          .getShipment()
          .transition(
              outcome.getStop() == null ? ShipmentStatus.DEFERRED : ShipmentStatus.ASSIGNED);
    plan.confirm(actor);
    day.seal(id);
    shipments.flush();
    return view(plan);
  }

  public PlanResponse cancel(Long id) {
    PlanningDay day = lockPlanDay(id);
    TransportPlan plan = find(id);
    if (plan.getStatus() == PlanStatus.CANCELLED) return view(plan);
    List<Route> planRoutes = routes.findAllByPlan_IdOrderById(id);
    if (plan.getStatus() == PlanStatus.CONFIRMED && Objects.equals(day.getActivePlanId(), id)) {
      if (planRoutes.stream().anyMatch(r -> r.getStatus() != RouteStatus.PLANNED))
        throw BusinessException.conflict("PLAN_ALREADY_STARTED", "A route already started");
      for (PlanShipment outcome : outcomes.findAllByPlan_IdOrderById(id)) {
        Shipment s = outcome.getShipment();
        if (s.getStatus() != ShipmentStatus.ASSIGNED && s.getStatus() != ShipmentStatus.DEFERRED)
          throw new IllegalStateException("Confirmed shipment state mismatch");
        s.transition(ShipmentStatus.READY);
      }
      day.reopen();
    } else if (plan.getStatus() != PlanStatus.DRAFT)
      throw BusinessException.conflict("PLAN_NOT_CANCELLABLE", "Plan cannot be cancelled");
    planRoutes.forEach(Route::cancel);
    plan.cancel();
    shipments.flush();
    return view(plan);
  }

  @Transactional(readOnly = true)
  public PlanResponse get(Long id) {
    return view(find(id));
  }

  @Transactional(readOnly = true)
  public PageResponse<PlanSummary> list(Long dayId, int page, int size) {
    if (page < 0 || size < 1 || size > 100) throw BusinessException.invalid("Invalid pagination");
    days.find(dayId);
    var p =
        plans.findAllByDay_Id(
            dayId,
            PageRequest.of(
                page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
    return new PageResponse<>(
        p.getContent().stream()
            .map(
                x ->
                    new PlanSummary(
                        x.getId(),
                        x.getStatus().name(),
                        x.getCreatedAt(),
                        x.getDistanceM(),
                        x.getTotalCost()))
            .toList(),
        page,
        size,
        p.getTotalElements(),
        p.getTotalPages());
  }

  private PlanningDay lockPlanDay(Long id) {
    return days.lock(plans.findDayId(id).orElseThrow(() -> BusinessException.missing("Plan")));
  }

  private TransportPlan find(Long id) {
    return plans.findById(id).orElseThrow(() -> BusinessException.missing("Plan"));
  }

  private PlanningModel.Input input(PlanningDay day, int serviceTime) {
    var members =
        nodes.findAllByNetworkVersion_Id(day.getNetwork().getId()).stream()
            .collect(Collectors.toMap(n -> n.getLocation().getId(), Function.identity()));
    var vehicles =
        offers.findAllByDay_IdAndEnabledTrueOrderById(day.getId()).stream()
            .map(
                a ->
                    new PlanningModel.Vehicle(
                        a.getId(),
                        a.getVehicle().getId(),
                        a.getRegistration(),
                        a.getCapacityG(),
                        a.getFixedCost(),
                        a.getCostPerKm(),
                        a.getMaxRouteDurationS()))
            .toList();
    var parcels =
        shipments.findAllByDay_IdAndStatusOrderById(day.getId(), ShipmentStatus.READY).stream()
            .map(
                s -> {
                  NetworkNode n = members.get(s.getDestination().getId());
                  if (n == null)
                    throw new IllegalStateException("Shipment destination outside day network");
                  return new PlanningModel.Parcel(
                      s.getId(),
                      s.getReference(),
                      s.getDestination().getId(),
                      n.getLocationCodeSnapshot(),
                      n.getLocationNameSnapshot(),
                      s.getWeightG(),
                      PlanningModel.Priority.valueOf(s.getPriority().name()));
                })
            .toList();
    return new PlanningModel.Input(
        day.getId(),
        day.getInputRevision(),
        graphs.load(day.getNetwork().getId()),
        vehicles,
        parcels,
        serviceTime);
  }

  private PlanningModel.Result storedResult(TransportPlan plan, PlanningModel.Input current) {
    Map<Long, PlanningModel.Parcel> expected =
        current.parcels().stream()
            .collect(Collectors.toMap(PlanningModel.Parcel::id, Function.identity()));
    List<PlanShipment> saved = outcomes.findAllByPlan_IdOrderById(plan.getId());
    List<PlanningModel.Outcome> resultOutcomes = new ArrayList<>();
    for (PlanShipment o : saved) {
      var p = expected.get(o.getShipment().getId());
      if (p == null
          || !Objects.equals(p.reference(), o.getReferenceSnapshot())
          || p.destinationId() != o.getDestinationLocationId()
          || p.weightG() != o.getWeightG()
          || !p.priority().name().equals(o.getPriority())
          || !Objects.equals(p.destinationCode(), o.getDestinationCodeSnapshot())
          || !Objects.equals(p.destinationName(), o.getDestinationNameSnapshot()))
        throw new IllegalStateException("Stored shipment snapshot mismatch");
      if (!o.getOutcome().equals(o.getStop() == null ? "UNASSIGNED" : "ASSIGNED"))
        throw new IllegalStateException("Stored outcome mismatch");
      if (o.getStop() != null
          && (!o.getStop().getRoute().getPlan().getId().equals(plan.getId())
              || !o.getStop().getLocation().getId().equals(o.getDestinationLocationId())))
        throw new IllegalStateException("Stored stop mismatch");
      resultOutcomes.add(
          new PlanningModel.Outcome(
              p.id(),
              o.getStop() == null ? null : o.getStop().getRoute().getAvailability().getId(),
              o.getStop() == null ? null : o.getDestinationLocationId(),
              o.getReason() == null ? null : PlanningModel.Reason.valueOf(o.getReason())));
    }
    List<PlanningModel.Route> resultRoutes = new ArrayList<>();
    for (Route route : routes.findAllByPlan_IdOrderById(plan.getId())) {
      if (route.getStatus() != RouteStatus.PLANNED
          || stops.findAllByRoute_IdOrderBySequence(route.getId()).stream()
              .anyMatch(s -> s.getDeliveredAt() != null))
        throw new IllegalStateException("Draft contains executed/cancelled routes or stops");
      VehicleAvailability a = route.getAvailability();
      if (!a.getDay().getId().equals(plan.getDay().getId())
          || !route.getRegistration().equals(a.getRegistration())
          || route.getCapacityG() != a.getCapacityG()
          || route.getFixedCost().compareTo(a.getFixedCost()) != 0
          || route.getCostPerKm().compareTo(a.getCostPerKm()) != 0
          || route.getMaxRouteDurationS() != a.getMaxRouteDurationS())
        throw new IllegalStateException("Stored vehicle snapshot mismatch");
      List<PlanningModel.Leg> resultLegs = new ArrayList<>();
      for (RouteLeg l : legs.findAllByRoute_IdOrderBySequence(route.getId())) {
        if (!l.getFromNode().getNetworkVersion().getId().equals(plan.getNetwork().getId())
            || !l.getToNode().getNetworkVersion().getId().equals(plan.getNetwork().getId()))
          throw new IllegalStateException("Leg network mismatch");
        resultLegs.add(
            new PlanningModel.Leg(
                l.getFromNode().getLocation().getId(),
                l.getToNode().getLocation().getId(),
                l.getDistanceM(),
                l.getDurationS(),
                legEdges.findAllByLeg_IdOrderByEdgeSequence(l.getId()).stream()
                    .map(e -> e.getEdge().getId())
                    .toList()));
      }
      var ids =
          saved.stream()
              .filter(
                  o -> o.getStop() != null && o.getStop().getRoute().getId().equals(route.getId()))
              .map(o -> o.getShipment().getId())
              .toList();
      resultRoutes.add(
          new PlanningModel.Route(
              a.getId(),
              stops.findAllByRoute_IdOrderBySequence(route.getId()).stream()
                  .map(s -> s.getLocation().getId())
                  .toList(),
              ids,
              resultLegs,
              route.getWeightG(),
              route.getDistanceM(),
              route.getDurationS(),
              route.getCost()));
    }
    return new PlanningModel.Result(
        resultRoutes, resultOutcomes, plan.getDistanceM(), plan.getTotalCost());
  }

  private PlanResponse view(TransportPlan p) {
    List<PlanResponse.Route> routeDtos = new ArrayList<>();
    for (Route r : routes.findAllByPlan_IdOrderById(p.getId())) {
      var stopDtos =
          stops.findAllByRoute_IdOrderBySequence(r.getId()).stream()
              .map(
                  s ->
                      new PlanResponse.Stop(
                          s.getId(),
                          s.getLocation().getId(),
                          s.getSequence(),
                          s.getLocationCodeSnapshot(),
                          s.getLocationNameSnapshot(),
                          s.getDeliveredAt() == null ? "PENDING" : "DELIVERED",
                          s.getDeliveredAt()))
              .toList();
      var legDtos =
          legs.findAllByRoute_IdOrderBySequence(r.getId()).stream()
              .map(
                  l ->
                      new PlanResponse.Leg(
                          l.getSequence(),
                          l.getFromNode().getLocation().getId(),
                          l.getToNode().getLocation().getId(),
                          l.getDistanceM(),
                          l.getDurationS(),
                          legEdges.findAllByLeg_IdOrderByEdgeSequence(l.getId()).stream()
                              .map(e -> e.getEdge().getId())
                              .toList()))
              .toList();
      routeDtos.add(
          new PlanResponse.Route(
              r.getId(),
              r.getAvailability().getId(),
              r.getRegistration(),
              r.getCapacityG(),
              r.getWeightG(),
              r.getDistanceM(),
              r.getDurationS(),
              r.getCost(),
              BigDecimal.valueOf(r.getWeightG())
                  .multiply(BigDecimal.valueOf(100))
                  .divide(BigDecimal.valueOf(r.getCapacityG()), 2, RoundingMode.HALF_UP),
              r.getStatus().name(),
              stopDtos,
              legDtos));
    }
    var outcomeDtos =
        outcomes.findAllByPlan_IdOrderById(p.getId()).stream()
            .map(
                o ->
                    new PlanResponse.Outcome(
                        o.getShipment().getId(),
                        o.getReferenceSnapshot(),
                        o.getDestinationLocationId(),
                        o.getDestinationCodeSnapshot(),
                        o.getDestinationNameSnapshot(),
                        o.getWeightG(),
                        o.getPriority(),
                        o.getStop() == null ? null : o.getStop().getId(),
                        o.getOutcome(),
                        o.getReason()))
            .toList();
    return new PlanResponse(
        p.getId(),
        p.getDay().getId(),
        p.getNetwork().getId(),
        p.getInputRevision(),
        p.getAlgorithmVersion(),
        p.getServiceTimeS(),
        p.getStatus().name(),
        p.getStatus() == PlanStatus.DRAFT && p.getInputRevision() != p.getDay().getInputRevision(),
        p.getCreatedAt(),
        p.getConfirmedAt(),
        p.getConfirmedBy(),
        p.getDistanceM(),
        p.getTotalCost(),
        "RSD",
        routeDtos,
        outcomeDtos);
  }
}
