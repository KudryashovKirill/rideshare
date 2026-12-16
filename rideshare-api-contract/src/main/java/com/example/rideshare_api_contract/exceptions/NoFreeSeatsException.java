package com.example.rideshare_api_contract.exceptions;

public class NoFreeSeatsException extends RuntimeException {
    public NoFreeSeatsException(String message) {
        super(message);
    }
}
