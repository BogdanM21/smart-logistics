package com.smartlogistics.planning.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PlanResponse(
    Long id,
    Long dayId,
    Long networkVersionId,
    long inputRevision,
    String algorithmVersion,
    int serviceTimeS,
    String status,
    boolean stale,
    Instant createdAt,
    Instant confirmedAt,
    String confirmedBy,
    long distanceM,
    BigDecimal totalCost,
    String currency,
    List<Route> routes,
    List<Outcome> outcomes) {
  public record Route(
      Long id,
      Long availabilityId,
      String registration,
      long capacityG,
      long weightG,
      long distanceM,
      long durationS,
      BigDecimal cost,
      BigDecimal utilizationPercent,
      String status,
      List<Stop> stops,
      List<Leg> legs) {}

  public record Stop(
      Long id,
      Long locationId,
      int sequence,
      String code,
      String name,
      String status,
      Instant deliveredAt) {}

  public record Leg(
      int sequence,
      Long fromLocationId,
      Long toLocationId,
      long distanceM,
      long durationS,
      List<Long> edgeIds) {}

  public record Outcome(
      Long shipmentId,
      String reference,
      Long destinationLocationId,
      String destinationCode,
      String destinationName,
      long weightG,
      String priority,
      Long stopId,
      String outcome,
      String reason) {}
}
