package com.smartlogistics.planning.dto;

import com.smartlogistics.planning.entity.Priority;
import jakarta.validation.constraints.*;

public final class ShipmentRequests {
  private ShipmentRequests() {}

  public record Create(
      @NotBlank @Size(max = 100) String reference,
      @NotNull @Positive Long dayId,
      @NotNull @Positive Long destinationLocationId,
      @NotNull @Positive @Max(40000000) Long weightG,
      @NotNull Priority priority) {}

  public record Edit(
      @NotBlank @Size(max = 100) String reference,
      @NotNull @Positive Long destinationLocationId,
      @NotNull @Positive @Max(40000000) Long weightG,
      @NotNull Priority priority,
      @NotNull @PositiveOrZero Long version) {}

  public record Cancel(@NotNull @PositiveOrZero Long expectedVersion) {}

  public record Reschedule(
      @NotNull @PositiveOrZero Long expectedVersion,
      @NotNull @Positive Long expectedSourceDayId,
      @NotNull @Positive Long targetDayId) {}
}
