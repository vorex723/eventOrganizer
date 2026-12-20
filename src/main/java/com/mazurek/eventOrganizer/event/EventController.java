package com.mazurek.eventOrganizer.event;

import com.mazurek.eventOrganizer.event.dto.EventCreateDto;
import com.mazurek.eventOrganizer.event.dto.EventAttendeePageDto;
import com.mazurek.eventOrganizer.event.dto.EventDto;
import com.mazurek.eventOrganizer.event.dto.EventOverviewPageDto;
import com.mazurek.eventOrganizer.event.dto.EventUpdateDto;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class EventController {
    private final EventService eventService;


    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<EventDto> createEvent(@Valid @RequestBody EventCreateDto eventCreateDto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createEvent(eventCreateDto));
    }

    @PutMapping("/{eventId}")
    public ResponseEntity<EventDto> updateEvent(
            @Valid @RequestBody EventUpdateDto eventUpdateDto,
            @PathVariable UUID eventId) {
        return ResponseEntity.ok(eventService.updateEvent(eventUpdateDto, eventId));
    }

    @GetMapping("/{eventId}")
    public ResponseEntity<EventDto> getEventById(@PathVariable UUID eventId) {
        return ResponseEntity.ok(eventService.getEventById(eventId));
    }

    @GetMapping
    public ResponseEntity<EventOverviewPageDto> getEvents(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "upcoming", defaultValue = "true", required = false) boolean upcomingEventsOnly) {
        return ResponseEntity.ok(eventService.getEvents(page, upcomingEventsOnly));
    }

    @GetMapping("/{eventId}/attendees")
    public ResponseEntity<EventAttendeePageDto> getEventAttendees(
            @PathVariable UUID eventId,
            @RequestParam(name = "page", defaultValue = "0") int page) {
        return ResponseEntity.ok(eventService.getEventAttendees(eventId, page));
    }


    @PostMapping("/{eventId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> cancelEvent(@PathVariable UUID eventId) {
        eventService.cancelEvent(eventId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{eventId}/attend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> attendEvent(@PathVariable UUID eventId) {
        eventService.addAttendeeToEvent(eventId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{eventId}/attend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> leaveEvent(@PathVariable UUID eventId) {
        eventService.removeAttendeeFromEvent(eventId);
        return ResponseEntity.noContent().build();
    }
}
