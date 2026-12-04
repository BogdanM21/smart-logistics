package com.smartlogistics.network.service;

import com.smartlogistics.network.dto.CreateLocationRequest;
import com.smartlogistics.network.dto.LocationResponse;
import com.smartlogistics.network.entity.Location;
import com.smartlogistics.network.exception.DuplicateLocationCodeException;
import com.smartlogistics.network.exception.LocationNotFoundException;
import com.smartlogistics.network.repository.LocationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LocationService {
    private final LocationRepository locationRepository;

    public LocationService(LocationRepository locationRepository) {
        this.locationRepository = locationRepository;
    }

    public List<LocationResponse> findAll(){
        return locationRepository.findAll().stream().map(this::toResponse).toList();
    }

    public LocationResponse findById(Long id) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new LocationNotFoundException(
                        "Location not found"));

        return toResponse(location);
    }

    public LocationResponse create(CreateLocationRequest request) {
        if (locationRepository.existsByCode(request.code())) {
            throw new DuplicateLocationCodeException("Location code already exists");
        }

        Location location = new Location(
                request.code(),
                request.name(),
                true
        );

        try {
            return toResponse(locationRepository.save(location));
        } catch (DataIntegrityViolationException ex) {
            if (locationRepository.existsByCode(request.code())) {
                throw new DuplicateLocationCodeException(
                        "Location code already exists");
            }
            throw ex;
        }
    }

    private LocationResponse toResponse(Location location) {
        return new LocationResponse(
                location.getId(),
                location.getCode(),
                location.getName(),
                location.isActive()
        );
    }



}
