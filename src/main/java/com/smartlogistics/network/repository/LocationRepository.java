package com.smartlogistics.network.repository;

import com.smartlogistics.network.entity.Location;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationRepository extends JpaRepository<Location, Long> {

  boolean existsByCode(String code);

  java.util.Optional<Location> findByCode(String code);
}
