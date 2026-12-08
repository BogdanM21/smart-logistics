package com.smartlogistics.planning.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import com.smartlogistics.network.entity.*;
@Entity @Table(name="plan_shipment")
public class PlanShipment {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="plan_id",nullable=false) private TransportPlan plan;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="shipment_id",nullable=false) private Shipment shipment;
 @ManyToOne(fetch=FetchType.LAZY,optional=true) @JoinColumn(name="stop_id",nullable=true) private RouteStop stop;
 @Column(nullable=false,length=20) private String outcome;
 @Column(length=100) private String reason;
 @Column(nullable=false,length=100) private String referenceSnapshot;
 @Column(nullable=false) private Long destinationLocationId;
 @Column(nullable=false,length=50) private String destinationCodeSnapshot;
 @Column(nullable=false,length=150) private String destinationNameSnapshot;
 @Column(name="weight_g",nullable=false) private long weightG;
 @Column(nullable=false,length=20) private String priority;
 protected PlanShipment(){}
 public PlanShipment(TransportPlan plan,Shipment shipment,RouteStop stop,String reason,String code,String name){
  this.plan=plan;this.shipment=shipment;this.stop=stop;this.reason=reason;outcome=stop==null?"UNASSIGNED":"ASSIGNED";
  referenceSnapshot=shipment.getReference();destinationLocationId=shipment.getDestination().getId();
  destinationCodeSnapshot=code;destinationNameSnapshot=name;weightG=shipment.getWeightG();priority=shipment.getPriority().name();
 }
 public Long getId(){return id;}
 public TransportPlan getPlan(){return plan;}
 public Shipment getShipment(){return shipment;}
 public RouteStop getStop(){return stop;}
 public String getOutcome(){return outcome;}
 public String getReason(){return reason;}
 public String getReferenceSnapshot(){return referenceSnapshot;}
 public Long getDestinationLocationId(){return destinationLocationId;}
 public String getDestinationCodeSnapshot(){return destinationCodeSnapshot;}
 public String getDestinationNameSnapshot(){return destinationNameSnapshot;}
 public long getWeightG(){return weightG;}
 public String getPriority(){return priority;}

}
