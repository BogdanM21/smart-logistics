package com.smartlogistics.network.repository;

import com.smartlogistics.network.entity.RoadEdge;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoadEdgeRepository
        extends JpaRepository<RoadEdge, Long> {

    List<RoadEdge> findAllByNetworkVersion_Id(Long networkVersionId);
}