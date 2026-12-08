package com.smartlogistics.planning.service;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.planning.dto.PlanResponse;
import com.smartlogistics.planning.entity.*;
import com.smartlogistics.planning.repository.*;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ExecutionService {
  private final DayService days;
  private final PlanningDataService plans;
  private final RouteRepository routes;
  private final RouteStopRepository stops;
  private final PlanShipmentRepository outcomes;
  private final ShipmentRepository shipments;

  public ExecutionService(
      DayService days,
      PlanningDataService plans,
      RouteRepository routes,
      RouteStopRepository stops,
      PlanShipmentRepository outcomes,
      ShipmentRepository shipments) {
    this.days = days;
    this.plans = plans;
    this.routes = routes;
    this.stops = stops;
    this.outcomes = outcomes;
    this.shipments = shipments;
  }

  public PlanResponse start(Long routeId) {
    Route route = lockRoute(routeId);
    var plan = route.getPlan();
    if (route.getStatus() == RouteStatus.IN_PROGRESS) return plans.get(plan.getId());
    if (route.getStatus() != RouteStatus.PLANNED
        || (plan.getStatus() != PlanStatus.CONFIRMED && plan.getStatus() != PlanStatus.IN_PROGRESS))
      throw BusinessException.conflict("ROUTE_NOT_STARTABLE", "Route cannot start");
    route.start();
    plan.start();
    routes.flush();
    return plans.get(plan.getId());
  }

  public PlanResponse deliver(Long routeId, Long stopId) {
    Route route = lockRoute(routeId);
    var ordered = stops.findAllByRoute_IdOrderBySequence(routeId);
    RouteStop target =
        ordered.stream()
            .filter(s -> s.getId().equals(stopId))
            .findFirst()
            .orElseThrow(() -> BusinessException.missing("Stop in route"));
    if (target.getDeliveredAt() != null) return plans.get(route.getPlan().getId());
    if (route.getStatus() != RouteStatus.IN_PROGRESS
        || !ordered.stream()
            .filter(s -> s.getDeliveredAt() == null)
            .findFirst()
            .orElseThrow()
            .getId()
            .equals(stopId))
      throw BusinessException.conflict(
          "STOP_OUT_OF_ORDER", "Deliver the next pending stop of an active route");
    var assigned = outcomes.findAllByStop_IdOrderById(stopId);
    if (assigned.isEmpty()) throw new IllegalStateException("Empty delivery stop");
    for (PlanShipment o : assigned) {
      if (o.getShipment().getStatus() != ShipmentStatus.ASSIGNED)
        throw new IllegalStateException("Shipment not assigned");
      o.getShipment().transition(ShipmentStatus.DELIVERED);
    }
    target.deliver();
    shipments.flush();
    return plans.get(route.getPlan().getId());
  }

  public PlanResponse complete(Long routeId, boolean returnConfirmed) {
    Route route = lockRoute(routeId);
    TransportPlan plan = route.getPlan();
    if (route.getStatus() == RouteStatus.COMPLETED) return plans.get(plan.getId());
    if (!returnConfirmed
        || route.getStatus() != RouteStatus.IN_PROGRESS
        || stops.findAllByRoute_IdOrderBySequence(routeId).stream()
            .anyMatch(s -> s.getDeliveredAt() == null))
      throw BusinessException.conflict(
          "ROUTE_NOT_COMPLETABLE",
          "All stops and an explicit return-to-depot confirmation are required");
    route.complete();
    if (routes.findAllByPlan_IdOrderById(plan.getId()).stream()
        .allMatch(r -> r.getStatus() == RouteStatus.COMPLETED)) {
      plan.complete();
      plan.getDay().close();
    }
    routes.flush();
    return plans.get(plan.getId());
  }

  private Route lockRoute(Long routeId) {
    Long dayId = routes.findDayId(routeId).orElseThrow(() -> BusinessException.missing("Route"));
    PlanningDay day = days.lock(dayId);
    Route route = routes.findById(routeId).orElseThrow(() -> BusinessException.missing("Route"));
    if (!Objects.equals(day.getActivePlanId(), route.getPlan().getId())
        || !java.util.Set.of(PlanStatus.CONFIRMED, PlanStatus.IN_PROGRESS, PlanStatus.COMPLETED)
            .contains(route.getPlan().getStatus()))
      throw BusinessException.conflict("PLAN_NOT_ACTIVE", "Route must belong to the active plan");
    return route;
  }
}
