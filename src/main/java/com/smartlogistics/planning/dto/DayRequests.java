package com.smartlogistics.planning.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class DayRequests {
  private DayRequests() {}

  public record Create(@NotNull LocalDate serviceDate, @NotNull @Positive Long networkVersionId) {}

  public record Offer(
      @NotNull @Positive @Max(40000000) Long capacityG,
      @NotNull @PositiveOrZero @DecimalMax("1000000") @Digits(integer = 7, fraction = 2)
          BigDecimal fixedCost,
      @NotNull @PositiveOrZero @DecimalMax("1000000") @Digits(integer = 7, fraction = 4)
          BigDecimal costPerKm,
      @NotNull @Positive @Max(57600) Long maxRouteDurationS,
      @NotNull @PositiveOrZero Long expectedInputRevision) {}
}
