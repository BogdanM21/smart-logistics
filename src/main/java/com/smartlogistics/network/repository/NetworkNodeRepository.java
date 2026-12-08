package com.smartlogistics.network.repository;

import com.smartlogistics.network.entity.NetworkNode;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NetworkNodeRepository extends JpaRepository<NetworkNode, Long> {

  @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"location"})
  List<NetworkNode> findAllByNetworkVersion_Id(Long networkVersionId);

  boolean existsByNetworkVersion_IdAndLocation_Id(Long networkId, Long locationId);

  @Modifying
  @Query("DELETE FROM NetworkNode n WHERE n.networkVersion.id = :id")
  void deleteByNetworkVersionId(@Param("id") Long id);
}
