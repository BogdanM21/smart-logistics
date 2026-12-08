package com.smartlogistics.planning.service;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.network.entity.Location;
import com.smartlogistics.network.repository.*;
import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.entity.*;
import com.smartlogistics.planning.repository.ShipmentRepository;
import java.util.Objects;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ShipmentService {
  private final DayService days;
  private final ShipmentRepository shipments;
  private final LocationRepository locations;
  private final NetworkNodeRepository nodes;

  public ShipmentService(
      DayService days,
      ShipmentRepository shipments,
      LocationRepository locations,
      NetworkNodeRepository nodes) {
    this.days = days;
    this.shipments = shipments;
    this.locations = locations;
    this.nodes = nodes;
  }

  public ShipmentResponse create(ShipmentRequests.Create request) {
    PlanningDay day = days.lock(request.dayId());
    DayService.open(day);
    room(day);
    var destination = destination(day, request.destinationLocationId());
    var shipment =
        shipments.save(
            new Shipment(
                request.reference(), day, destination, request.weightG(), request.priority()));
    day.bump();
    shipments.flush();
    return response(shipment);
  }

  public ShipmentResponse edit(Long id, ShipmentRequests.Edit request) {
    Long candidate =
        shipments.findDayId(id).orElseThrow(() -> BusinessException.missing("Shipment"));
    PlanningDay day = days.lock(candidate);
    Shipment s = find(id);
    version(s, request.version());
    sameDay(s, candidate);
    DayService.open(day);
    ready(s);
    s.edit(
        request.reference(),
        destination(day, request.destinationLocationId()),
        request.weightG(),
        request.priority());
    day.bump();
    shipments.flush();
    return response(s);
  }

  public ShipmentResponse cancel(Long id, ShipmentRequests.Cancel request) {
    Long candidate =
        shipments.findDayId(id).orElseThrow(() -> BusinessException.missing("Shipment"));
    PlanningDay day = days.lock(candidate);
    Shipment s = find(id);
    version(s, request.expectedVersion());
    sameDay(s, candidate);
    DayService.open(day);
    ready(s);
    s.transition(ShipmentStatus.CANCELLED);
    day.bump();
    shipments.flush();
    return response(s);
  }

  public ShipmentResponse reschedule(Long id, ShipmentRequests.Reschedule request) {
    long sourceId = request.expectedSourceDayId(), targetId = request.targetDayId();
    if (sourceId == targetId)
      throw BusinessException.conflict("INVALID_TARGET_DAY", "Target must be later");
    PlanningDay first = days.lock(Math.min(sourceId, targetId));
    PlanningDay second = days.lock(Math.max(sourceId, targetId));
    PlanningDay source = sourceId < targetId ? first : second,
        target = sourceId < targetId ? second : first;
    Shipment s = find(id);
    version(s, request.expectedVersion());
    sameDay(s, sourceId);
    if (!((source.getState() == DayState.OPEN && s.getStatus() == ShipmentStatus.READY)
        || (source.getState() == DayState.CLOSED && s.getStatus() == ShipmentStatus.DEFERRED)))
      throw BusinessException.conflict(
          "SHIPMENT_NOT_TRANSFERABLE", "Source state does not permit rescheduling");
    DayService.open(target);
    if (!target.getServiceDate().isAfter(source.getServiceDate()))
      throw BusinessException.conflict("INVALID_TARGET_DAY", "Target date must be strictly later");
    destination(target, s.getDestination().getId());
    room(target);
    s.reschedule(target);
    source.bump();
    target.bump();
    shipments.flush();
    return response(s);
  }

  @Transactional(readOnly = true)
  public ShipmentResponse get(Long id) {
    return response(find(id));
  }

  @Transactional(readOnly = true)
  public PageResponse<ShipmentResponse> list(
      Long dayId, ShipmentStatus status, Priority priority, int page, int size) {
    if (page < 0 || size < 1 || size > 100) throw BusinessException.invalid("Invalid pagination");
    Specification<Shipment> filter =
        (root, query, cb) -> {
          var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
          if (dayId != null) predicates.add(cb.equal(root.get("day").get("id"), dayId));
          if (status != null) predicates.add(cb.equal(root.get("status"), status));
          if (priority != null) predicates.add(cb.equal(root.get("priority"), priority));
          return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    var result = shipments.findAll(filter, PageRequest.of(page, size, Sort.by("id")));
    return new PageResponse<>(
        result.getContent().stream().map(this::response).toList(),
        page,
        size,
        result.getTotalElements(),
        result.getTotalPages());
  }

  private Shipment find(Long id) {
    return shipments.findById(id).orElseThrow(() -> BusinessException.missing("Shipment"));
  }

  private void room(PlanningDay day) {
    if (shipments.findAllByDay_IdAndStatusOrderById(day.getId(), ShipmentStatus.READY).size()
        >= 100)
      throw BusinessException.conflict("DAY_SHIPMENT_LIMIT", "At most 100 READY shipments");
  }

  private Location destination(PlanningDay day, Long id) {
    if (day.getNetwork().getDepotLocation().getId().equals(id)
        || !nodes.existsByNetworkVersion_IdAndLocation_Id(day.getNetwork().getId(), id))
      throw BusinessException.conflict(
          "INVALID_DESTINATION", "Destination must be a non-depot node in the day's network");
    return locations.findById(id).orElseThrow(() -> BusinessException.missing("Location"));
  }

  private void version(Shipment s, Long expected) {
    if (!Objects.equals(s.getVersion(), expected))
      throw BusinessException.conflict("SHIPMENT_STALE", "Shipment version changed");
  }

  private void sameDay(Shipment s, Long dayId) {
    if (!s.getDay().getId().equals(dayId))
      throw BusinessException.conflict("SHIPMENT_SOURCE_CHANGED", "Shipment source day changed");
  }

  private void ready(Shipment s) {
    if (s.getStatus() != ShipmentStatus.READY)
      throw BusinessException.conflict("SHIPMENT_NOT_READY", "Shipment must be READY");
  }

  private ShipmentResponse response(Shipment s) {
    return new ShipmentResponse(
        s.getId(),
        s.getReference(),
        s.getDay().getId(),
        s.getDestination().getId(),
        s.getWeightG(),
        s.getPriority().name(),
        s.getStatus().name(),
        s.getVersion());
  }
}
