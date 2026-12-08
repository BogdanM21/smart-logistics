package com.smartlogistics.planning.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import com.smartlogistics.network.entity.*;
@Entity @Table(name="transport_plan")
public class TransportPlan {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="day_id",nullable=false) private PlanningDay day;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="network_version_id",nullable=false) private RoadNetworkVersion network;
 @Column(nullable=false) private long inputRevision;
 @Column(nullable=false,length=100) private String algorithmVersion;
 @Column(name="service_time_s",nullable=false) private int serviceTimeS;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private PlanStatus status;
 @Column(nullable=false) private Instant createdAt;
  private Instant confirmedAt;
 @Column(length=100) private String confirmedBy;
 @Column(name="distance_m",nullable=false) private long distanceM;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal totalCost;
 protected TransportPlan(){}
 public TransportPlan(PlanningDay day,String algorithm,int serviceTime,long distance,BigDecimal cost){
  this.day=day;network=day.getNetwork();inputRevision=day.getInputRevision();algorithmVersion=algorithm;
  serviceTimeS=serviceTime;distanceM=distance;totalCost=cost;status=PlanStatus.DRAFT;createdAt=Instant.now();
 }
 public Long getId(){return id;}
 public PlanningDay getDay(){return day;}
 public RoadNetworkVersion getNetwork(){return network;}
 public long getInputRevision(){return inputRevision;}
 public String getAlgorithmVersion(){return algorithmVersion;}
 public int getServiceTimeS(){return serviceTimeS;}
 public PlanStatus getStatus(){return status;}
 public Instant getCreatedAt(){return createdAt;}
 public Instant getConfirmedAt(){return confirmedAt;}
 public String getConfirmedBy(){return confirmedBy;}
 public long getDistanceM(){return distanceM;}
 public BigDecimal getTotalCost(){return totalCost;}
 public void confirm(String actor){status=PlanStatus.CONFIRMED;confirmedAt=Instant.now();confirmedBy=actor;}
 public void cancel(){status=PlanStatus.CANCELLED;} public void start(){status=PlanStatus.IN_PROGRESS;}
 public void complete(){status=PlanStatus.COMPLETED;}
}
