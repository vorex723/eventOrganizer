package com.mazurek.eventOrganizer.exception.file;

public class NotFileOwnerException extends RuntimeException {

    public static final String DEFAULT_MESSAGE = "You are not owner of this file.";

    public NotFileOwnerException() {
        super(DEFAULT_MESSAGE);
    }

    public NotFileOwnerException(String message) {
        super(message);
    }

    public NotFileOwnerException(String message, Throwable cause) {
        super(message, cause);
    }

    public NotFileOwnerException(Throwable cause) {
        super(cause);
    }

    protected NotFileOwnerException(String message, Throwable cause, boolean enableSuppression, boolean writableStackTrace) {
        super(message, cause, enableSuppression, writableStackTrace);
    }
}
