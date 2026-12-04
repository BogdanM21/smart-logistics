package com.smartlogistics.fleet;

public class DuplicateVehicleRegistrationException extends RuntimeException{

    public DuplicateVehicleRegistrationException(String message){
        super(message);
    }
}
