package com.smartlogistics.network;

public class NetworkNotFoundException extends RuntimeException {

    public NetworkNotFoundException(String message) {
        super(message);
    }
}