package com.mazurek.eventOrganizer.exception.event;

public class EventAlreadyCancelledException extends RuntimeException {

    public static final String DEFAULT_MESSAGE = "Event has already been cancelled.";

    public EventAlreadyCancelledException() {
        super(DEFAULT_MESSAGE);
    }

    public EventAlreadyCancelledException(String message) {
        super(message);
    }

    public EventAlreadyCancelledException(String message, Throwable cause) {
        super(message, cause);
    }

    public EventAlreadyCancelledException(Throwable cause) {
        super(cause);
    }
}
