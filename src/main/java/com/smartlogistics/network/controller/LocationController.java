package com.smartlogistics.network.controller;

import com.smartlogistics.network.dto.CreateLocationRequest;
import com.smartlogistics.network.dto.LocationResponse;
import com.smartlogistics.network.service.LocationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class LocationController {
  private final LocationService locationService;

  public LocationController(LocationService locationService) {
    this.locationService = locationService;
  }

  @GetMapping("/api/v1/locations")
  public List<LocationResponse> findAll() {
    return locationService.findAll();
  }

  @GetMapping("/api/v1/locations/{id}")
  public LocationResponse findById(@PathVariable @Positive Long id) {
    return locationService.findById(id);
  }

  @PostMapping("/api/v1/locations")
  public ResponseEntity<LocationResponse> create(
      @Valid @RequestBody CreateLocationRequest request) {

    LocationResponse response = locationService.create(request);

    return ResponseEntity.created(URI.create("/api/v1/locations/" + response.id())).body(response);
  }
}
