package com.linkup.exception;

public class MessageAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MessageAccessException(String message) {
        super(message);
    }
}