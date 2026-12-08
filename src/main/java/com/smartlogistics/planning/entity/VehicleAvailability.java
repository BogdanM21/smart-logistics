package com.smartlogistics.planning.entity;
import com.smartlogistics.fleet.entity.Vehicle;
import jakarta.persistence.*;
import java.math.BigDecimal;
@Entity @Table(name="vehicle_availability")
public class VehicleAvailability {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="day_id",nullable=false) private PlanningDay day;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="vehicle_id",nullable=false) private Vehicle vehicle;
 @Column(nullable=false,length=20) private String registration;
 @Column(name="capacity_g",nullable=false) private long capacityG;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal fixedCost;
 @Column(nullable=false,precision=19,scale=4) private BigDecimal costPerKm;
 @Column(name="max_route_duration_s",nullable=false) private long maxRouteDurationS;
 @Column(nullable=false) private boolean enabled;
 protected VehicleAvailability(){}
 public VehicleAvailability(PlanningDay day,Vehicle vehicle){this.day=day;this.vehicle=vehicle;}
 public void configure(long capacity,BigDecimal fixed,BigDecimal rate,long duration){
  registration=vehicle.getRegistration();capacityG=capacity;fixedCost=fixed;costPerKm=rate;maxRouteDurationS=duration;enabled=true;
 }
 public void disable(){enabled=false;}
 public Long getId(){return id;} public PlanningDay getDay(){return day;} public Vehicle getVehicle(){return vehicle;}
 public String getRegistration(){return registration;} public long getCapacityG(){return capacityG;}
 public BigDecimal getFixedCost(){return fixedCost;} public BigDecimal getCostPerKm(){return costPerKm;}
 public long getMaxRouteDurationS(){return maxRouteDurationS;} public boolean isEnabled(){return enabled;}
}
