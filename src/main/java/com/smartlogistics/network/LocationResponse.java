package com.smartlogistics.network;

public record LocationResponse(
        Long id,
        String code,
        String name,
        boolean active
) {
}