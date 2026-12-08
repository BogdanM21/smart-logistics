package com.smartlogistics.planning.dto;

public record ShipmentResponse(
    Long id,
    String reference,
    Long dayId,
    Long destinationLocationId,
    long weightG,
    String priority,
    String status,
    Long version) {}
