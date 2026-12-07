package com.smartlogistics.network.repository;

import com.smartlogistics.network.entity.RoadNetworkVersion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RoadNetworkVersionRepository
        extends JpaRepository<RoadNetworkVersion, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT n FROM RoadNetworkVersion n WHERE n.id = :id")
    Optional<RoadNetworkVersion> findByIdForUpdate(@Param("id") Long id);

}