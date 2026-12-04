package com.smartlogistics.network.repository;

import com.smartlogistics.network.entity.NetworkNode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NetworkNodeRepository
        extends JpaRepository<NetworkNode, Long> {

    List<NetworkNode> findAllByNetworkVersion_Id(Long networkVersionId);
}