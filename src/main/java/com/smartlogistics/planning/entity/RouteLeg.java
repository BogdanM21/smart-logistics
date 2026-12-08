package com.smartlogistics.planning.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import com.smartlogistics.network.entity.*;
@Entity @Table(name="route_leg")
public class RouteLeg {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="route_id",nullable=false) private Route route;
 @Column(name="leg_sequence",nullable=false) private int sequence;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="from_node_id",nullable=false) private NetworkNode fromNode;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="to_node_id",nullable=false) private NetworkNode toNode;
 @Column(name="distance_m",nullable=false) private long distanceM;
 @Column(name="duration_s",nullable=false) private long durationS;
 protected RouteLeg(){}
 public RouteLeg(Route route,int sequence,NetworkNode from,NetworkNode to,long distance,long duration){
  this.route=route;this.sequence=sequence;fromNode=from;toNode=to;distanceM=distance;durationS=duration;
 }
 public Long getId(){return id;}
 public Route getRoute(){return route;}
 public int getSequence(){return sequence;}
 public NetworkNode getFromNode(){return fromNode;}
 public NetworkNode getToNode(){return toNode;}
 public long getDistanceM(){return distanceM;}
 public long getDurationS(){return durationS;}

}
