package com.smartlogistics.network.controller;

import com.smartlogistics.network.dto.CreateNetworkRequest;
import com.smartlogistics.network.dto.NetworkResponse;
import com.smartlogistics.network.service.RoadNetworkService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class RoadNetworkController {

  private final RoadNetworkService networkService;

  public RoadNetworkController(RoadNetworkService networkService) {
    this.networkService = networkService;
  }

  @PutMapping("/api/v1/networks/{id}/graph")
  public NetworkResponse graph(
      @PathVariable @Positive Long id,
      @Valid @RequestBody com.smartlogistics.network.dto.UpdateNetworkGraphRequest request) {
    return networkService.updateGraph(id, request);
  }

  @PostMapping("/api/v1/networks/{id}/publish")
  public NetworkResponse publish(@PathVariable @Positive Long id) {
    return networkService.publish(id);
  }

  @GetMapping("/api/v1/networks/{id}")
  public NetworkResponse findById(@PathVariable @Positive Long id) {
    return networkService.findById(id);
  }

  @PostMapping("/api/v1/networks")
  public ResponseEntity<NetworkResponse> create(@Valid @RequestBody CreateNetworkRequest request) {

    NetworkResponse response = networkService.create(request);

    return ResponseEntity.created(URI.create("/api/v1/networks/" + response.id())).body(response);
  }
}
