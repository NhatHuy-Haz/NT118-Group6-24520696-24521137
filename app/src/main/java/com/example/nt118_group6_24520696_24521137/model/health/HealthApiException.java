package com.example.nt118_group6_24520696_24521137.model.health;

/** Exception returned by the Health API layer with the HTTP status code preserved. */
public class HealthApiException extends Exception {

    private final int statusCode;

    public HealthApiException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
