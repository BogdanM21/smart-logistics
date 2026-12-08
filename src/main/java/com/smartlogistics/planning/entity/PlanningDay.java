package com.smartlogistics.planning.entity;
import com.smartlogistics.network.entity.RoadNetworkVersion;
import jakarta.persistence.*;
import java.time.LocalDate;
@Entity @Table(name="planning_day")
public class PlanningDay {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,unique=true) private LocalDate serviceDate;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="network_version_id",nullable=false) private RoadNetworkVersion network;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private DayState state=DayState.OPEN;
 @Column(nullable=false) private long inputRevision;
 private Long activePlanId;
 protected PlanningDay(){}
 public PlanningDay(LocalDate date,RoadNetworkVersion network){this.serviceDate=date;this.network=network;}
 public Long getId(){return id;} public LocalDate getServiceDate(){return serviceDate;}
 public RoadNetworkVersion getNetwork(){return network;} public DayState getState(){return state;}
 public long getInputRevision(){return inputRevision;} public Long getActivePlanId(){return activePlanId;}
 public void bump(){inputRevision=Math.incrementExact(inputRevision);}
 public void seal(Long planId){state=DayState.SEALED;activePlanId=planId;bump();}
 public void reopen(){state=DayState.OPEN;activePlanId=null;bump();}
 public void close(){state=DayState.CLOSED;}
}
