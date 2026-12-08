package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.TransportPlan;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface TransportPlanRepository extends JpaRepository<TransportPlan, Long> {
  @Query("select p.day.id from TransportPlan p where p.id=:id")
  Optional<Long> findDayId(@Param("id") Long id);

  org.springframework.data.domain.Page<TransportPlan> findAllByDay_Id(
      Long dayId, org.springframework.data.domain.Pageable pageable);
}
