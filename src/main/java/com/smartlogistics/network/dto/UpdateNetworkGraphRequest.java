package com.smartlogistics.network.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record UpdateNetworkGraphRequest(
        @NotEmpty @Size(max = 1000)
        List<@NotNull @Positive Long> locationIds,

        @NotNull @Size(max = 5000)
        List<@NotNull @Valid RoadEdgeRequest> edges
) {
}