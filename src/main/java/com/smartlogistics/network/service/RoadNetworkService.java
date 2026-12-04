package com.smartlogistics.network.service;

import com.smartlogistics.network.dto.CreateNetworkRequest;
import com.smartlogistics.network.dto.NetworkResponse;
import com.smartlogistics.network.entity.Location;
import com.smartlogistics.network.entity.RoadNetworkVersion;
import com.smartlogistics.network.exception.LocationNotFoundException;
import com.smartlogistics.network.exception.NetworkNotFoundException;
import com.smartlogistics.network.repository.LocationRepository;
import com.smartlogistics.network.repository.RoadNetworkVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoadNetworkService {

    private final RoadNetworkVersionRepository networkRepository;
    private final LocationRepository locationRepository;

    public RoadNetworkService(
            RoadNetworkVersionRepository networkRepository,
            LocationRepository locationRepository) {
        this.networkRepository = networkRepository;
        this.locationRepository = locationRepository;
    }

    @Transactional(readOnly = true)
    public NetworkResponse findById(Long id) {
        RoadNetworkVersion network = networkRepository.findById(id)
                .orElseThrow(() -> new NetworkNotFoundException(
                        "Network not found"));

        return toResponse(network);
    }

    private NetworkResponse toResponse(RoadNetworkVersion network) {
        return new NetworkResponse(
                network.getId(),
                network.getStatus(),
                network.getDepotLocation().getId(),
                network.getCreatedAt()
        );
    }

    @Transactional
    public NetworkResponse create(CreateNetworkRequest request) {

        Location depot = locationRepository
                .findById(request.depotLocationId())
                .orElseThrow(() -> new LocationNotFoundException(
                        "Location not found"));

        RoadNetworkVersion network = new RoadNetworkVersion(depot);

        return toResponse(networkRepository.save(network));
    }
}