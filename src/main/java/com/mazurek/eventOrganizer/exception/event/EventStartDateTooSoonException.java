package com.mazurek.eventOrganizer.exception.event;

public class EventStartDateTooSoonException extends RuntimeException {

    public static final String DEFAULT_MESSAGE =
            "Event start date must be strictly later than the current server minute plus 48 hours when changed.";

    public EventStartDateTooSoonException() {
        super(DEFAULT_MESSAGE);
    }

    public EventStartDateTooSoonException(String message) {
        super(message);
    }

    public EventStartDateTooSoonException(String message, Throwable cause) {
        super(message, cause);
    }

    public EventStartDateTooSoonException(Throwable cause) {
        super(cause);
    }
}
