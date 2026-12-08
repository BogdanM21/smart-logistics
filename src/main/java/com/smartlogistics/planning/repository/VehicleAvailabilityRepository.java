package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.VehicleAvailability;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleAvailabilityRepository extends JpaRepository<VehicleAvailability, Long> {
  Optional<VehicleAvailability> findByDay_IdAndVehicle_Id(Long dayId, Long vehicleId);

  List<VehicleAvailability> findAllByDay_IdAndEnabledTrueOrderById(Long dayId);
}
