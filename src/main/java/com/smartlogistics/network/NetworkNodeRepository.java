package com.smartlogistics.network;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NetworkNodeRepository
        extends JpaRepository<NetworkNode, Long> {

    List<NetworkNode> findAllByNetworkVersion_Id(Long networkVersionId);
}