package com.smartlogistics.fleet;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    boolean existsByRegistration(String registration);
    boolean existsByRegistrationAndIdNot(String registration, Long id);
}