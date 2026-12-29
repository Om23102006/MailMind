package com.mailmind.backend.exception;

import org.springframework.http.HttpStatus;

public class EmailSendException extends RuntimeException {

    private final HttpStatus status;

    public EmailSendException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
