package com.smartlogistics.planning.controller;

import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.security.Principal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class PlanController {
  private final PlanningService planning;
  private final PlanningDataService data;
  private final ExecutionService execution;

  public PlanController(
      PlanningService planning, PlanningDataService data, ExecutionService execution) {
    this.planning = planning;
    this.data = data;
    this.execution = execution;
  }

  @PostMapping("/api/v1/planning-days/{id}/plans")
  public ResponseEntity<PlanResponse> generate(@PathVariable @Positive Long id) {
    var result = planning.generate(id);
    return ResponseEntity.created(URI.create("/api/v1/plans/" + result.id())).body(result);
  }

  @GetMapping("/api/v1/planning-days/{id}/plans")
  public PageResponse<PlanSummary> history(
      @PathVariable @Positive Long id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return data.list(id, page, size);
  }

  @GetMapping("/api/v1/plans/{id}")
  public PlanResponse get(@PathVariable @Positive Long id) {
    return data.get(id);
  }

  @PostMapping("/api/v1/plans/{id}/confirm")
  public PlanResponse confirm(
      @PathVariable @Positive Long id,
      @Valid @RequestBody PlanRequests.Confirm request,
      Principal principal) {
    return data.confirm(
        id,
        request.acceptPartial(),
        principal == null ? "LOCAL_UNAUTHENTICATED" : principal.getName());
  }

  @PostMapping("/api/v1/plans/{id}/cancel")
  public PlanResponse cancel(@PathVariable @Positive Long id) {
    return data.cancel(id);
  }

  @PostMapping("/api/v1/routes/{id}/start")
  public PlanResponse start(@PathVariable @Positive Long id) {
    return execution.start(id);
  }

  @PostMapping("/api/v1/routes/{id}/stops/{stopId}/deliver")
  public PlanResponse deliver(
      @PathVariable @Positive Long id, @PathVariable @Positive Long stopId) {
    return execution.deliver(id, stopId);
  }

  @PostMapping("/api/v1/routes/{id}/complete")
  public PlanResponse complete(
      @PathVariable @Positive Long id, @Valid @RequestBody PlanRequests.Complete request) {
    return execution.complete(id, request.returnToDepotConfirmed());
  }
}
