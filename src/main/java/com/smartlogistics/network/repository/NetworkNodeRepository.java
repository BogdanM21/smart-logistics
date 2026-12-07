package com.smartlogistics.network.repository;

import com.smartlogistics.network.entity.NetworkNode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NetworkNodeRepository
        extends JpaRepository<NetworkNode, Long> {

    List<NetworkNode> findAllByNetworkVersion_Id(Long networkVersionId);

    @Modifying
    @Query("DELETE FROM NetworkNode n WHERE n.networkVersion.id = :id")
    void deleteByNetworkVersionId(@Param("id") Long id);
}