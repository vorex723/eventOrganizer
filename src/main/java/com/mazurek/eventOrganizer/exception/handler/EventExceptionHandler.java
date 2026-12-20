package com.mazurek.eventOrganizer.exception.handler;

import com.mazurek.eventOrganizer.exception.ErrorMessageDto;
import com.mazurek.eventOrganizer.exception.ApiErrorCode;
import com.mazurek.eventOrganizer.exception.event.AlreadyAttendingEventException;
import com.mazurek.eventOrganizer.exception.event.EventAlreadyCancelledException;
import com.mazurek.eventOrganizer.exception.event.EventAlreadyHadPlaceException;
import com.mazurek.eventOrganizer.exception.event.EventCapacityReachedException;
import com.mazurek.eventOrganizer.exception.event.EventCapacityTooSmallException;
import com.mazurek.eventOrganizer.exception.event.EventNotFoundException;
import com.mazurek.eventOrganizer.exception.event.EventOwnerAlreadyAttendsEventException;
import com.mazurek.eventOrganizer.exception.event.EventOwnerMustAttendEventException;
import com.mazurek.eventOrganizer.exception.event.EventStartDateTooSoonException;
import com.mazurek.eventOrganizer.exception.event.NotEventAttendeeException;
import com.mazurek.eventOrganizer.exception.event.NotEventOwnerException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class EventExceptionHandler extends BaseDomainExceptionHandler {

    @ExceptionHandler(EventNotFoundException.class)
    public ResponseEntity<ErrorMessageDto> handleEventNotFoundException(EventNotFoundException exception) {
        return buildErrorResponse(HttpStatus.NOT_FOUND, ApiErrorCode.EVENT_NOT_FOUND, exception);
    }

    @ExceptionHandler(NotEventOwnerException.class)
    public ResponseEntity<ErrorMessageDto> handleNotEventOwnerException(NotEventOwnerException exception) {
        return buildErrorResponse(HttpStatus.FORBIDDEN, ApiErrorCode.NOT_EVENT_OWNER, exception);
    }

    @ExceptionHandler(EventAlreadyHadPlaceException.class)
    public ResponseEntity<ErrorMessageDto> handleEventAlreadyHadPlaceException(EventAlreadyHadPlaceException exception) {
        return buildErrorResponse(HttpStatus.CONFLICT, ApiErrorCode.EVENT_ALREADY_STARTED, exception);
    }

    @ExceptionHandler(EventAlreadyCancelledException.class)
    public ResponseEntity<ErrorMessageDto> handleEventAlreadyCancelledException(EventAlreadyCancelledException exception) {
        return buildErrorResponse(HttpStatus.CONFLICT, ApiErrorCode.EVENT_ALREADY_CANCELLED, exception);
    }

    @ExceptionHandler(EventOwnerAlreadyAttendsEventException.class)
    public ResponseEntity<ErrorMessageDto> handleEventOwnerAlreadyAttendsEventException(EventOwnerAlreadyAttendsEventException exception) {
        return buildErrorResponse(HttpStatus.CONFLICT, ApiErrorCode.EVENT_OWNER_CANNOT_ATTEND, exception);
    }

    @ExceptionHandler(AlreadyAttendingEventException.class)
    public ResponseEntity<ErrorMessageDto> handleAlreadyAttendingEventException(AlreadyAttendingEventException exception) {
        return buildErrorResponse(HttpStatus.CONFLICT, ApiErrorCode.ALREADY_ATTENDING_EVENT, exception);
    }

    @ExceptionHandler(EventCapacityReachedException.class)
    public ResponseEntity<ErrorMessageDto> handleEventCapacityReachedException(EventCapacityReachedException exception) {
        return buildErrorResponse(HttpStatus.CONFLICT, ApiErrorCode.EVENT_FULL, exception);
    }

    @ExceptionHandler(EventCapacityTooSmallException.class)
    public ResponseEntity<ErrorMessageDto> handleEventCapacityTooSmallException(EventCapacityTooSmallException exception) {
        return buildErrorResponse(HttpStatus.CONFLICT, ApiErrorCode.EVENT_CAPACITY_BELOW_ATTENDEES, exception);
    }

    @ExceptionHandler(EventStartDateTooSoonException.class)
    public ResponseEntity<ErrorMessageDto> handleEventStartDateTooSoonException(EventStartDateTooSoonException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorMessageDto(
                        HttpStatus.BAD_REQUEST.value(),
                        ApiErrorCode.VALIDATION_FAILED,
                        exception.getMessage(),
                        Map.of("eventStartDate", exception.getMessage())));
    }

    @ExceptionHandler(EventOwnerMustAttendEventException.class)
    public ResponseEntity<ErrorMessageDto> handleEventOwnerMustAttendEventException(EventOwnerMustAttendEventException exception) {
        return buildErrorResponse(HttpStatus.CONFLICT, ApiErrorCode.EVENT_OWNER_CANNOT_LEAVE, exception);
    }

    @ExceptionHandler(NotEventAttendeeException.class)
    public ResponseEntity<ErrorMessageDto> handleNotAttendeeException(NotEventAttendeeException exception) {
        return buildErrorResponse(HttpStatus.FORBIDDEN, ApiErrorCode.NOT_EVENT_ATTENDEE, exception);
    }
}
