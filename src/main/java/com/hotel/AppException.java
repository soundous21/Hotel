package com.hotel;

/** A problem the user can understand: it carries the HTTP status and a message to show. */
public class AppException extends RuntimeException {

    private final int status;

    public AppException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
