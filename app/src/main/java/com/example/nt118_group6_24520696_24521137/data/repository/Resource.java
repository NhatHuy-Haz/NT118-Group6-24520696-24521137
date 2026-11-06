package com.example.nt118_group6_24520696_24521137.data.repository;

public class Resource<T> {

    public enum Status {
        IDLE,
        LOADING,
        SUCCESS,
        ERROR
    }

    private final Status status;
    private final T data;
    private final String message;
    private final String errorCode;

    private Resource(Status status, T data, String message, String errorCode) {
        this.status = status;
        this.data = data;
        this.message = message;
        this.errorCode = errorCode;
    }

    public static <T> Resource<T> idle() {
        return new Resource<>(Status.IDLE, null, null, null);
    }

    public static <T> Resource<T> loading() {
        return new Resource<>(Status.LOADING, null, null, null);
    }

    public static <T> Resource<T> success(T data, String message) {
        return new Resource<>(Status.SUCCESS, data, message, null);
    }

    public static <T> Resource<T> error(String message, String errorCode) {
        return new Resource<>(Status.ERROR, null, message, errorCode);
    }

    public Status getStatus() {
        return status;
    }

    public T getData() {
        return data;
    }

    public String getMessage() {
        return message;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public boolean isLoading() {
        return status == Status.LOADING;
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    public boolean isError() {
        return status == Status.ERROR;
    }
}

