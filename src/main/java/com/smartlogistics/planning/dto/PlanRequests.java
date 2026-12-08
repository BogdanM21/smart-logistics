package com.smartlogistics.planning.dto;

import jakarta.validation.constraints.NotNull;

public final class PlanRequests {
  private PlanRequests() {}

  public record Confirm(@NotNull Boolean acceptPartial) {}

  public record Complete(@NotNull Boolean returnToDepotConfirmed) {}
}
