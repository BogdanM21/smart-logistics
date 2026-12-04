package com.smartlogistics.network.dto;

import com.smartlogistics.network.entity.NetworkStatus;

import java.time.Instant;

public record NetworkResponse(
        Long id,
        NetworkStatus status,
        Long depotLocationId,
        Instant createdAt
) {
}