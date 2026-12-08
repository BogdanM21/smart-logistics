package com.smartlogistics.planning.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import com.smartlogistics.network.entity.*;
@Entity @Table(name="route")
public class Route {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="plan_id",nullable=false) private TransportPlan plan;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="availability_id",nullable=false) private VehicleAvailability availability;
 @Column(nullable=false,length=20) private String registration;
 @Column(name="capacity_g",nullable=false) private long capacityG;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal fixedCost;
 @Column(nullable=false,precision=19,scale=4) private BigDecimal costPerKm;
 @Column(name="max_route_duration_s",nullable=false) private long maxRouteDurationS;
 @Column(name="weight_g",nullable=false) private long weightG;
 @Column(name="distance_m",nullable=false) private long distanceM;
 @Column(name="duration_s",nullable=false) private long durationS;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal cost;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private RouteStatus status;
 protected Route(){}
 public Route(TransportPlan plan,VehicleAvailability a,long weight,long distance,long duration,BigDecimal cost){
  this.plan=plan;availability=a;registration=a.getRegistration();capacityG=a.getCapacityG();fixedCost=a.getFixedCost();
  costPerKm=a.getCostPerKm();maxRouteDurationS=a.getMaxRouteDurationS();weightG=weight;distanceM=distance;durationS=duration;
  this.cost=cost;status=RouteStatus.PLANNED;
 }
 public Long getId(){return id;}
 public TransportPlan getPlan(){return plan;}
 public VehicleAvailability getAvailability(){return availability;}
 public String getRegistration(){return registration;}
 public long getCapacityG(){return capacityG;}
 public BigDecimal getFixedCost(){return fixedCost;}
 public BigDecimal getCostPerKm(){return costPerKm;}
 public long getMaxRouteDurationS(){return maxRouteDurationS;}
 public long getWeightG(){return weightG;}
 public long getDistanceM(){return distanceM;}
 public long getDurationS(){return durationS;}
 public BigDecimal getCost(){return cost;}
 public RouteStatus getStatus(){return status;}
 public void start(){status=RouteStatus.IN_PROGRESS;} public void complete(){status=RouteStatus.COMPLETED;}
 public void cancel(){status=RouteStatus.CANCELLED;}
}
