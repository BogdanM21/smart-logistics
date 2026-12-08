package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.PlanShipment;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface PlanShipmentRepository extends JpaRepository<PlanShipment, Long> {
  List<PlanShipment> findAllByPlan_IdOrderById(Long planId);

  List<PlanShipment> findAllByStop_IdOrderById(Long stopId);
}
