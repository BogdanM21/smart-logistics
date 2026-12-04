package com.smartlogistics.fleet.repository;

import com.smartlogistics.fleet.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    boolean existsByRegistration(String registration);
    boolean existsByRegistrationAndIdNot(String registration, Long id);
}