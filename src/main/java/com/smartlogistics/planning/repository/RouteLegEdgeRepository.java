package com.smartlogistics.planning.repository;

import com.smartlogistics.planning.entity.RouteLegEdge;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface RouteLegEdgeRepository extends JpaRepository<RouteLegEdge, RouteLegEdge.Key> {
  List<RouteLegEdge> findAllByLeg_IdOrderByEdgeSequence(Long legId);
}
