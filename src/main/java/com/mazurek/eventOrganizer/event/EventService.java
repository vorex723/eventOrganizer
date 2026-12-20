package com.mazurek.eventOrganizer.event;

import com.mazurek.eventOrganizer.event.dto.EventCreateDto;
import com.mazurek.eventOrganizer.event.dto.EventAttendeePageDto;
import com.mazurek.eventOrganizer.event.dto.EventDto;
import com.mazurek.eventOrganizer.event.dto.EventOverviewPageDto;
import com.mazurek.eventOrganizer.event.dto.EventUpdateDto;

import java.util.UUID;

public interface EventService {
    EventOverviewPageDto getEvents(int pageNumber, boolean upcomingEventsOnly);
    EventDto getEventById(UUID id);
    EventAttendeePageDto getEventAttendees(UUID eventId, int pageNumber);
    EventOverviewPageDto getUserEventsByUserId(UUID userId, int pageNumber, boolean upcomingEventsOnly);
    EventOverviewPageDto getCurrentUserAttendingEvents(int pageNumber, boolean upcomingEventsOnly);
    EventOverviewPageDto getCityEventsByCityId(UUID cityId, int pageNumber, boolean upcomingEventsOnly);
    EventOverviewPageDto getTagEventsByTagName(String tagName, int pageNumber, boolean upcomingEventsOnly);

    EventDto createEvent(EventCreateDto eventCreateDto);
    void addAttendeeToEvent(UUID eventId);
    void removeAttendeeFromEvent(UUID eventId);

    EventDto updateEvent(EventUpdateDto eventUpdateDto, UUID eventId);
    void cancelEvent(UUID eventId);

}
