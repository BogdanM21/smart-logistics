package com.smartlogistics.network.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "network_node")
public class NetworkNode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "network_version_id", nullable = false)
    private RoadNetworkVersion networkVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "location_id", nullable = false)
    private Location location;

    @Column(name = "location_code_snapshot", length = 50)
    private String locationCodeSnapshot;

    @Column(name = "location_name_snapshot", length = 150)
    private String locationNameSnapshot;

    protected NetworkNode() {
    }

    public NetworkNode(RoadNetworkVersion networkVersion,
                       Location location) {
        this.networkVersion = networkVersion;
        this.location = location;
    }

    public void snapshot() { locationCodeSnapshot = location.getCode(); locationNameSnapshot = location.getName(); }

    public Long getId() {
        return id;
    }

    public RoadNetworkVersion getNetworkVersion() {
        return networkVersion;
    }

    public Location getLocation() {
        return location;
    }

    public String getLocationCodeSnapshot() {
        return locationCodeSnapshot;
    }

    public String getLocationNameSnapshot() {
        return locationNameSnapshot;
    }
}