package com.smartlogistics.fleet.exception;

public class DuplicateVehicleRegistrationException extends RuntimeException{

    public DuplicateVehicleRegistrationException(String message){
        super(message);
    }
}
