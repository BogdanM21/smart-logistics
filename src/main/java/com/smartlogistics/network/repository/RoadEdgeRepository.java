package com.smartlogistics.network.repository;

import com.smartlogistics.network.entity.RoadEdge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RoadEdgeRepository
        extends JpaRepository<RoadEdge, Long> {

    List<RoadEdge> findAllByNetworkVersion_Id(Long networkVersionId);

    @Modifying
    @Query("DELETE FROM RoadEdge e WHERE e.networkVersion.id = :id")
    void deleteByNetworkVersionId(@Param("id") Long id);
}