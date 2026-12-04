package com.smartlogistics.network.dto;

import jakarta.validation.constraints.*;

public record CreateNetworkRequest(
        @NotNull @Positive Long depotLocationId
) {
}