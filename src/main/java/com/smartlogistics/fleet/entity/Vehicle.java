package com.smartlogistics.fleet.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "vehicle")
public class Vehicle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String registration;

    @Column(name = "capacity_g", nullable = false)
    private long capacityG;

    @Column(name = "fixed_cost", nullable = false, precision = 19, scale = 2)
    private BigDecimal fixedCost;

    @Column(name = "cost_per_km", nullable = false, precision = 19, scale = 4)
    private BigDecimal costPerKm;

    @Column(nullable = false)
    private boolean active;

    @Version
    @Column(nullable = false)
    private Long version;

    public Vehicle(String registration, long capacityG, BigDecimal fixedCost, BigDecimal costPerKm, boolean active) {
        this.registration = registration;
        this.capacityG = capacityG;
        this.fixedCost = fixedCost;
        this.costPerKm = costPerKm;
        this.active = active;
    }

    protected Vehicle() {
    }

    public Long getId() {
        return id;
    }

    public String getRegistration() {
        return registration;
    }

    public long getCapacityG() {
        return capacityG;
    }

    public BigDecimal getFixedCost() {
        return fixedCost;
    }

    public BigDecimal getCostPerKm() {
        return costPerKm;
    }

    public boolean isActive() {
        return active;
    }

    public Long getVersion() {
        return version;
    }

    public void update(String registration, long capacityG,
                       BigDecimal fixedCost, BigDecimal costPerKm) {
        this.registration = registration;
        this.capacityG = capacityG;
        this.fixedCost = fixedCost;
        this.costPerKm = costPerKm;
    }
}