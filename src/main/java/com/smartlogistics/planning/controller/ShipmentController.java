package com.smartlogistics.planning.controller;

import com.smartlogistics.planning.dto.*;
import com.smartlogistics.planning.entity.Priority;
import com.smartlogistics.planning.entity.ShipmentStatus;
import com.smartlogistics.planning.service.ShipmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/shipments")
public class ShipmentController {
  private final ShipmentService service;

  public ShipmentController(ShipmentService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<ShipmentResponse> create(
      @Valid @RequestBody ShipmentRequests.Create request) {
    var result = service.create(request);
    return ResponseEntity.created(URI.create("/api/v1/shipments/" + result.id())).body(result);
  }

  @GetMapping("/{id}")
  public ShipmentResponse get(@PathVariable @Positive Long id) {
    return service.get(id);
  }

  @GetMapping
  public PageResponse<ShipmentResponse> list(
      @RequestParam(required = false) @Positive Long dayId,
      @RequestParam(required = false) ShipmentStatus status,
      @RequestParam(required = false) Priority priority,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return service.list(dayId, status, priority, page, size);
  }

  @PutMapping("/{id}")
  public ShipmentResponse edit(
      @PathVariable @Positive Long id, @Valid @RequestBody ShipmentRequests.Edit r) {
    return service.edit(id, r);
  }

  @PostMapping("/{id}/cancel")
  public ShipmentResponse cancel(
      @PathVariable @Positive Long id, @Valid @RequestBody ShipmentRequests.Cancel r) {
    return service.cancel(id, r);
  }

  @PostMapping("/{id}/reschedule")
  public ShipmentResponse reschedule(
      @PathVariable @Positive Long id, @Valid @RequestBody ShipmentRequests.Reschedule r) {
    return service.reschedule(id, r);
  }
}
