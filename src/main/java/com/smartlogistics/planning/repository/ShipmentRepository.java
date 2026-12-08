package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ShipmentRepository
    extends JpaRepository<Shipment, Long>, JpaSpecificationExecutor<Shipment> {
  @Query("select s.day.id from Shipment s where s.id=:id")
  Optional<Long> findDayId(@Param("id") Long id);

  List<Shipment> findAllByDay_IdAndStatusOrderById(Long dayId, ShipmentStatus status);
}
