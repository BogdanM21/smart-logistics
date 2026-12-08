package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.PlanningDay;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface PlanningDayRepository extends JpaRepository<PlanningDay, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select d from PlanningDay d where d.id=:id")
  Optional<PlanningDay> lockById(@Param("id") Long id);
}
