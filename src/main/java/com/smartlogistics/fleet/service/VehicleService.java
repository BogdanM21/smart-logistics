package com.smartlogistics.fleet.service;

import com.smartlogistics.fleet.dto.CreateVehicleRequest;
import com.smartlogistics.fleet.dto.UpdateVehicleRequest;
import com.smartlogistics.fleet.dto.VehicleResponse;
import com.smartlogistics.fleet.entity.Vehicle;
import com.smartlogistics.fleet.exception.DuplicateVehicleRegistrationException;
import com.smartlogistics.fleet.exception.VehicleNotFoundException;
import com.smartlogistics.fleet.exception.VehicleVersionConflictException;
import com.smartlogistics.fleet.repository.VehicleRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.List;

@Service
public class VehicleService {
    private final VehicleRepository vehicleRepository;

    public VehicleService(VehicleRepository vehicleRepository){
        this.vehicleRepository = vehicleRepository;
    }

    private VehicleResponse toResponse(Vehicle vehicle){
        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getRegistration(),
                vehicle.getCapacityG(),
                vehicle.getFixedCost(),
                vehicle.getCostPerKm(),
                vehicle.isActive(),
                vehicle.getVersion()
        );
    }

    public List<VehicleResponse> findAll(){
        return vehicleRepository.findAll().stream().map(this::toResponse).toList();
    }

    public VehicleResponse findById(Long id){
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new VehicleNotFoundException("Vehicle not found"));

        return toResponse(vehicle);
    }

    public VehicleResponse create(CreateVehicleRequest request){
        if(vehicleRepository.existsByRegistration(request.registration())){
            throw new DuplicateVehicleRegistrationException("Registration with that code already exists.");
        }

        Vehicle vehicle = new Vehicle(
                request.registration(),
                request.capacityG(),
                request.fixedCost(),
                request.costPerKm(),
                true
        );

        try{
            return toResponse(vehicleRepository.save(vehicle));
        } catch(DataIntegrityViolationException ex) {
            if(vehicleRepository.existsByRegistration(request.registration())) {
                throw new DuplicateVehicleRegistrationException("Registration with that code already exists.");
            }
            throw ex;
        }
    }

    @Transactional
    public VehicleResponse update(Long id, UpdateVehicleRequest request) {

        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new VehicleNotFoundException("Vehicle not found"));

        if (!vehicle.getVersion().equals(request.version())) {
            throw new VehicleVersionConflictException("Vehicle version is outdated");
        }

        if (vehicleRepository.existsByRegistrationAndIdNot(request.registration(), id)) {
            throw new DuplicateVehicleRegistrationException("Registration already exists");
        }

        vehicle.update(
                request.registration(),
                request.capacityG(),
                request.fixedCost(),
                request.costPerKm()
        );

        try {
            vehicleRepository.flush();

        } catch (OptimisticLockingFailureException ex) {
            throw new VehicleVersionConflictException(
                    "Vehicle version is outdated");

        } catch (DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof SQLException sqlEx
                    && sqlEx.getErrorCode() == 1062) {

                throw new DuplicateVehicleRegistrationException(
                        "Registration already exists");
            }

            throw ex;
        }

        return toResponse(vehicle);
    }

}
