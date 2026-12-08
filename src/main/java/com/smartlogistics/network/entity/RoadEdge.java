package com.smartlogistics.network.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "road_edge")
public class RoadEdge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "network_version_id", nullable = false)
    private RoadNetworkVersion networkVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_node_id", nullable = false)
    private NetworkNode fromNode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_node_id", nullable = false)
    private NetworkNode toNode;

    @Column(name = "distance_m", nullable = false)
    private long distanceM;

    @Column(name = "duration_s", nullable = false)
    private long durationS;

    protected RoadEdge() {
    }

    public RoadEdge(RoadNetworkVersion networkVersion,
                    NetworkNode fromNode,
                    NetworkNode toNode,
                    long distanceM,
                    long durationS) {
        this.networkVersion = networkVersion;
        this.fromNode = fromNode;
        this.toNode = toNode;
        this.distanceM = distanceM;
        this.durationS = durationS;
    }

    public Long getId() {
        return id;
    }

    public RoadNetworkVersion getNetworkVersion() {
        return networkVersion;
    }

    public NetworkNode getFromNode() {
        return fromNode;
    }

    public NetworkNode getToNode() {
        return toNode;
    }

    public long getDistanceM() {
        return distanceM;
    }

    public long getDurationS() {
        return durationS;
    }
}