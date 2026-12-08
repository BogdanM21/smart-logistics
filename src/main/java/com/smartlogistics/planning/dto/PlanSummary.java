package com.smartlogistics.planning.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PlanSummary(
    Long id, String status, Instant createdAt, long distanceM, BigDecimal totalCost) {}
