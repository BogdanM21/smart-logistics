package com.smartlogistics.network.dto;

import jakarta.validation.constraints.*;

public record RoadEdgeRequest(
        @NotNull @Positive Long fromLocationId,
        @NotNull @Positive Long toLocationId,
        @NotNull @Positive @Max(10_000_000) Long distanceM,
        @NotNull @Positive @Max(86_400) Long durationS
) {
}