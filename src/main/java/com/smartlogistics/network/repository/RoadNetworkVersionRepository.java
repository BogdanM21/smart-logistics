package com.smartlogistics.network.repository;

import com.smartlogistics.network.entity.RoadNetworkVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoadNetworkVersionRepository
        extends JpaRepository<RoadNetworkVersion, Long> {
}