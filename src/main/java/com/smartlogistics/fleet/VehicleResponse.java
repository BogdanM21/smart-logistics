package com.smartlogistics.fleet;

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
