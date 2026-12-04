package com.smartlogistics.common;

import com.smartlogistics.fleet.exception.DuplicateVehicleRegistrationException;
import com.smartlogistics.fleet.exception.VehicleNotFoundException;
import com.smartlogistics.fleet.exception.VehicleVersionConflictException;
import com.smartlogistics.network.exception.DuplicateLocationCodeException;
import com.smartlogistics.network.exception.LocationNotFoundException;
import com.smartlogistics.network.exception.NetworkNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DuplicateLocationCodeException.class)
    public ProblemDetail handleDuplicateLocationCode(
            DuplicateLocationCodeException ex) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, ex.getMessage());

        problem.setProperty("code", "DUPLICATE_LOCATION_CODE");

        return problem;
    }


    @ExceptionHandler(LocationNotFoundException.class)
    public ProblemDetail handleLocationNotFound(LocationNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, ex.getMessage());

        problem.setProperty("code", "LOCATION_NOT_FOUND");

        return problem;
    }

    @ExceptionHandler(DuplicateVehicleRegistrationException.class)
    public ProblemDetail handleDuplicateVehicleRegistration(
            DuplicateVehicleRegistrationException ex){

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, ex.getMessage());

        problem.setProperty("code", "DUPLICATE_VEHICLE_REGISTRATION");

        return problem;
    }

    @ExceptionHandler(VehicleNotFoundException.class)
    public ProblemDetail handleVehicleNotFoundProblemDetail(
            VehicleNotFoundException ex){
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, ex.getMessage());

        problem.setProperty("code", "VEHICLE_NOT_FOUND");

        return problem;
    }

    @ExceptionHandler(VehicleVersionConflictException.class)
    public ProblemDetail handleVehicleVersionConflict(
            VehicleVersionConflictException ex){

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, ex.getMessage());

        problem.setProperty("code", "VEHICLE_VERSION_CONFLICT");

        return problem;
    }

    @ExceptionHandler(NetworkNotFoundException.class)
    public ProblemDetail handleNetworkNotFound(NetworkNotFoundException ex) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, ex.getMessage());

        problem.setProperty("code", "NETWORK_NOT_FOUND");

        return problem;
    }
}