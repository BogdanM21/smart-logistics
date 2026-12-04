package com.smartlogistics.network;

import java.time.Instant;

public record NetworkResponse(
        Long id,
        NetworkStatus status,
        Long depotLocationId,
        Instant createdAt
) {
}