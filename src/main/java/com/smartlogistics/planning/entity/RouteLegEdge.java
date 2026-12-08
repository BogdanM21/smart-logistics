package com.smartlogistics.planning.entity;
import com.smartlogistics.network.entity.RoadEdge;
import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;
@Entity @Table(name="route_leg_edge") @IdClass(RouteLegEdge.Key.class)
public class RouteLegEdge {
 @Id @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="leg_id",nullable=false) private RouteLeg leg;
 @Id @Column(nullable=false) private int edgeSequence;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="edge_id",nullable=false) private RoadEdge edge;
 protected RouteLegEdge(){}
 public RouteLegEdge(RouteLeg leg,int sequence,RoadEdge edge){this.leg=leg;edgeSequence=sequence;this.edge=edge;}
 public RoadEdge getEdge(){return edge;} public int getEdgeSequence(){return edgeSequence;}
 public static class Key implements Serializable {
  public Long leg;public int edgeSequence;
  public Key(){}
  @Override public boolean equals(Object other){return other instanceof Key k && Objects.equals(leg,k.leg) && edgeSequence==k.edgeSequence;}
  @Override public int hashCode(){return Objects.hash(leg,edgeSequence);}
 }
}
