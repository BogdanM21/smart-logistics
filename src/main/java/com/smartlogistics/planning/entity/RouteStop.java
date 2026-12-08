package com.smartlogistics.planning.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import com.smartlogistics.network.entity.*;
@Entity @Table(name="route_stop")
public class RouteStop {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="route_id",nullable=false) private Route route;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="location_id",nullable=false) private Location location;
 @Column(name="stop_sequence",nullable=false) private int sequence;
 @Column(nullable=false,length=50) private String locationCodeSnapshot;
 @Column(nullable=false,length=150) private String locationNameSnapshot;
  private Instant deliveredAt;
 protected RouteStop(){}
 public RouteStop(Route route,Location location,int sequence,String code,String name){
  this.route=route;this.location=location;this.sequence=sequence;locationCodeSnapshot=code;locationNameSnapshot=name;
 }
 public Long getId(){return id;}
 public Route getRoute(){return route;}
 public Location getLocation(){return location;}
 public int getSequence(){return sequence;}
 public String getLocationCodeSnapshot(){return locationCodeSnapshot;}
 public String getLocationNameSnapshot(){return locationNameSnapshot;}
 public Instant getDeliveredAt(){return deliveredAt;}
 public void deliver(){deliveredAt=Instant.now();}
}
