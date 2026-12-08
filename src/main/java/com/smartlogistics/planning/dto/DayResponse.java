package com.smartlogistics.planning.dto;

import java.time.LocalDate;

public record DayResponse(
    Long id,
    LocalDate serviceDate,
    Long networkVersionId,
    String state,
    long inputRevision,
    Long activePlanId) {}
