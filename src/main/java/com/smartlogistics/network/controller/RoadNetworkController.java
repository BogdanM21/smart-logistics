package com.smartlogistics.network.controller;

import com.smartlogistics.network.dto.CreateNetworkRequest;
import com.smartlogistics.network.dto.NetworkResponse;
import com.smartlogistics.network.service.RoadNetworkService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
public class RoadNetworkController {

    private final RoadNetworkService networkService;

    public RoadNetworkController(RoadNetworkService networkService) {
        this.networkService = networkService;
    }

    @GetMapping("/api/v1/networks/{id}")
    public NetworkResponse findById(@PathVariable Long id) {
        return networkService.findById(id);
    }

    @PostMapping("/api/v1/networks")
    public ResponseEntity<NetworkResponse> create(
            @Valid @RequestBody CreateNetworkRequest request) {

        NetworkResponse response = networkService.create(request);

        return ResponseEntity
                .created(URI.create("/api/v1/networks/" + response.id()))
                .body(response);
    }
}