package com.smartlogistics.network;

import jakarta.validation.constraints.*;

public record CreateNetworkRequest(
        @NotNull @Positive Long depotLocationId
) {
}