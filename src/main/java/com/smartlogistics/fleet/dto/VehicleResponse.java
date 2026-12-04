package com.smartlogistics.fleet.dto;

import java.math.BigDecimal;

public record VehicleResponse(
        Long id,
        String registration,
        long capacityG,
        BigDecimal fixedCost,
        BigDecimal costPerKm,
        boolean active,
        Long version
) {

}
