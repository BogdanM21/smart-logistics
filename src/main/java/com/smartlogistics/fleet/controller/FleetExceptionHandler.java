package com.smartlogistics.fleet.controller;

import com.smartlogistics.common.GlobalExceptionHandler;
import com.smartlogistics.fleet.exception.*;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

@org.springframework.core.annotation.Order(0)
@RestControllerAdvice
public class FleetExceptionHandler {
  @ExceptionHandler(DuplicateVehicleRegistrationException.class)
  public ProblemDetail handleDuplicateVehicleRegistrationException(
      DuplicateVehicleRegistrationException e) {
    return GlobalExceptionHandler.problem(409, "DUPLICATE_VEHICLE_REGISTRATION", e.getMessage());
  }

  @ExceptionHandler(VehicleNotFoundException.class)
  public ProblemDetail handleVehicleNotFoundException(VehicleNotFoundException e) {
    return GlobalExceptionHandler.problem(404, "VEHICLE_NOT_FOUND", e.getMessage());
  }

  @ExceptionHandler(VehicleVersionConflictException.class)
  public ProblemDetail handleVehicleVersionConflictException(VehicleVersionConflictException e) {
    return GlobalExceptionHandler.problem(409, "VEHICLE_VERSION_CONFLICT", e.getMessage());
  }
}
