package com.smartlogistics.planning.controller;

import com.smartlogistics.common.BusinessException;
import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.service.DayService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/planning-days")
public class DayController {
  private final DayService service;

  public DayController(DayService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<DayResponse> create(@Valid @RequestBody DayRequests.Create request) {
    var result = service.create(request);
    return ResponseEntity.created(URI.create("/api/v1/planning-days/" + result.id())).body(result);
  }

  @GetMapping("/{id}")
  public DayResponse find(@PathVariable @Positive Long id) {
    return service.find(id);
  }

  @PutMapping("/{id}/vehicles/{vehicleId}")
  public ResponseEntity<AvailabilityResponse> offer(
      @PathVariable @Positive Long id,
      @PathVariable @Positive Long vehicleId,
      @Valid @RequestBody DayRequests.Offer request) {
    var result = service.offer(id, vehicleId, request);
    return result.created()
        ? ResponseEntity.created(
                URI.create("/api/v1/planning-days/" + id + "/vehicles/" + vehicleId))
            .body(result)
        : ResponseEntity.ok(result);
  }

  @GetMapping("/{id}/vehicles/{vehicleId}")
  public AvailabilityResponse availability(
      @PathVariable @Positive Long id, @PathVariable @Positive Long vehicleId) {
    return service.availability(id, vehicleId);
  }

  @DeleteMapping("/{id}/vehicles/{vehicleId}")
  public ResponseEntity<Void> disable(
      @PathVariable @Positive Long id,
      @PathVariable @Positive Long vehicleId,
      @RequestParam long expectedInputRevision) {
    if (expectedInputRevision < 0) throw BusinessException.invalid("Revision must be nonnegative");
    service.disable(id, vehicleId, expectedInputRevision);
    return ResponseEntity.noContent().build();
  }
}
