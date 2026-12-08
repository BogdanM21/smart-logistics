package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.Route;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface RouteRepository extends JpaRepository<Route, Long> {
  List<Route> findAllByPlan_IdOrderById(Long planId);

  @Query("select r.plan.day.id from Route r where r.id=:id")
  Optional<Long> findDayId(@Param("id") Long id);
}
