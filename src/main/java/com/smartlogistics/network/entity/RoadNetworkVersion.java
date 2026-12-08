package com.smartlogistics.network.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "road_network_version")
public class RoadNetworkVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NetworkStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "depot_location_id", nullable = false)
    private Location depotLocation;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RoadNetworkVersion() {
    }

    public RoadNetworkVersion(Location depotLocation) {
        this.depotLocation = depotLocation;
        this.status = NetworkStatus.DRAFT;
        this.createdAt = Instant.now();
    }

    public void publish() { status = NetworkStatus.PUBLISHED; }

    public Long getId() {
        return id;
    }

    public NetworkStatus getStatus() {
        return status;
    }

    public Location getDepotLocation() {
        return depotLocation;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}