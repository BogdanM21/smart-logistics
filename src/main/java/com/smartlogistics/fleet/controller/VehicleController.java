package com.smartlogistics.fleet.controller;

import com.smartlogistics.fleet.dto.CreateVehicleRequest;
import com.smartlogistics.fleet.dto.UpdateVehicleRequest;
import com.smartlogistics.fleet.dto.VehicleResponse;
import com.smartlogistics.fleet.service.VehicleService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
public class VehicleController {
    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService){
        this.vehicleService = vehicleService;
    }

    @GetMapping("/api/v1/vehicles")
    public List<VehicleResponse> findAll(){
        return vehicleService.findAll();
    }

    @GetMapping("/api/v1/vehicles/{id}")
    public VehicleResponse findById(@PathVariable Long id){
        return vehicleService.findById(id);
    }

    @PostMapping("/api/v1/vehicles")
    public ResponseEntity<VehicleResponse> create(@Valid @RequestBody CreateVehicleRequest request){
        VehicleResponse response = vehicleService.create(request);

        return ResponseEntity
                .created(URI.create("/api/v1/vehicles/" + response.id()))
                .body(response);
    }

    @PutMapping("/api/v1/vehicles/{id}")
    public VehicleResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateVehicleRequest request) {
        return vehicleService.update(id, request);
    }


}
