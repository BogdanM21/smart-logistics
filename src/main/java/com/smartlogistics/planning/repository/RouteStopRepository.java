package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.RouteStop;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface RouteStopRepository extends JpaRepository<RouteStop, Long> {
  List<RouteStop> findAllByRoute_IdOrderBySequence(Long routeId);
}
