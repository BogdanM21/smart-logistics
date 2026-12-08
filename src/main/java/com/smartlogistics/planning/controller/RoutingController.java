package com.smartlogistics.planning.controller;

import com.smartlogistics.planning.engine.PlanningModel;
import com.smartlogistics.planning.service.GraphService;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.*;

@RestController
public class RoutingController {
  private final GraphService service;

  public RoutingController(GraphService service) {
    this.service = service;
  }

  @GetMapping("/api/v1/networks/{id}/shortest-path")
  public PlanningModel.Path path(
      @PathVariable @Positive Long id,
      @RequestParam @Positive Long fromLocationId,
      @RequestParam @Positive Long toLocationId) {
    return service.shortestPath(id, fromLocationId, toLocationId);
  }
}
