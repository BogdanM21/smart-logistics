package com.smartlogistics.fleet.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record UpdateVehicleRequest(
        @NotBlank @Size(max = 20) String registration,
        @NotNull @Positive @Max(40_000_000) Long capacityG,
        @NotNull @PositiveOrZero @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal fixedCost,
        @NotNull @PositiveOrZero @DecimalMax("1000000") @Digits(integer = 7, fraction = 4) BigDecimal costPerKm,
        @NotNull @PositiveOrZero Long version
) {
}
