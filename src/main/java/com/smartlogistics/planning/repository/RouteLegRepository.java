package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.RouteLeg;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface RouteLegRepository extends JpaRepository<RouteLeg, Long> {
  @EntityGraph(attributePaths = {"fromNode.location", "toNode.location"})
  List<RouteLeg> findAllByRoute_IdOrderBySequence(Long routeId);
}
