package com.smartlogistics.planning.dto;

import java.math.BigDecimal;

public record AvailabilityResponse(
    Long id,
    Long dayId,
    Long vehicleId,
    String registration,
    long capacityG,
    BigDecimal fixedCost,
    BigDecimal costPerKm,
    long maxRouteDurationS,
    boolean enabled,
    long inputRevision,
    boolean created) {}
