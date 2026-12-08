package com.smartlogistics.planning.entity;
import com.smartlogistics.network.entity.Location;
import jakarta.persistence.*;
import java.time.Instant;
@Entity @Table(name="shipment")
public class Shipment {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,unique=true,length=100) private String reference;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="day_id",nullable=false) private PlanningDay day;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="destination_location_id",nullable=false) private Location destination;
 @Column(name="weight_g",nullable=false) private long weightG;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private Priority priority;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private ShipmentStatus status=ShipmentStatus.READY;
 @Version @Column(nullable=false) private Long version;
 @Column(nullable=false) private Instant createdAt=Instant.now();
 protected Shipment(){}
 public Shipment(String reference,PlanningDay day,Location destination,long weight,Priority priority){
  this.day=day;edit(reference,destination,weight,priority);
 }
 public void edit(String reference,Location destination,long weight,Priority priority){this.reference=reference;this.destination=destination;weightG=weight;this.priority=priority;}
 public void reschedule(PlanningDay target){day=target;status=ShipmentStatus.READY;}
 public void transition(ShipmentStatus target){status=target;}
 public Long getId(){return id;} public String getReference(){return reference;} public PlanningDay getDay(){return day;}
 public Location getDestination(){return destination;} public long getWeightG(){return weightG;}
 public Priority getPriority(){return priority;} public ShipmentStatus getStatus(){return status;}
 public Long getVersion(){return version;} public Instant getCreatedAt(){return createdAt;}
}
