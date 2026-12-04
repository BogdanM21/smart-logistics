package com.smartlogistics.network.dto;

public record LocationResponse(
        Long id,
        String code,
        String name,
        boolean active
) {
}