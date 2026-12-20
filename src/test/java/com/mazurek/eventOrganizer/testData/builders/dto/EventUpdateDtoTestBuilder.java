package com.mazurek.eventOrganizer.testData.builders.dto;

import com.mazurek.eventOrganizer.event.dto.EventUpdateDto;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import static com.mazurek.eventOrganizer.testData.TestConstants.*;

public class EventUpdateDtoTestBuilder {

    private String name = EventConstants.FIRST_EVENT_NAME;
    private String shortDescription = EventConstants.FIRST_EVENT_SHORT_DESC;
    private String longDescription = EventConstants.FIRST_EVENT_LONG_DESC;
    private Instant eventStartDate = TimeConstants.ONE_WEEK_FROM_NOW;
    private String cityExternalId = CitiesConstants.WARSAW_EXTERNAL_ID;
    private String exactAddress = EventConstants.FIRST_EVENT_ADDRESS;
    private Set<String> tags = new HashSet<>(TagConstants.DEFAULT_EVENT_TAGS);
    private Integer maxAttendees = EventConstants.DEFAULT_MAX_ATTENDEES;

    public static EventUpdateDtoTestBuilder updatedEvent() {
        return new EventUpdateDtoTestBuilder()
                .name(EventConstants.EVENT_UPDATE_NAME)
                .shortDescription(EventConstants.EVENT_UPDATE_SHORT_DESCRIPTION)
                .longDescription(EventConstants.EVENT_UPDATE_LONG_DESCRIPTION)
                .eventStartDate(TimeConstants.EVENT_UPDATE_START_DATE)
                .cityExternalId(CitiesConstants.KRAKOW_EXTERNAL_ID)
                .exactAddress(EventConstants.EVENT_UPDATE_EXACT_ADDRESS)
                .tags(new HashSet<>(TagConstants.EVENT_UPDATE_TAGS));
    }


    public EventUpdateDtoTestBuilder name(String name) {
        this.name = name;
        return this;
    }

    public EventUpdateDtoTestBuilder shortDescription(String shortDescription) {
        this.shortDescription = shortDescription;
        return this;
    }

    public EventUpdateDtoTestBuilder longDescription(String longDescription) {
        this.longDescription = longDescription;
        return this;
    }

    public EventUpdateDtoTestBuilder eventStartDate(Instant eventStartDate) {
        this.eventStartDate = eventStartDate;
        return this;
    }

    public EventUpdateDtoTestBuilder cityExternalId(String cityExternalId) {
        this.cityExternalId = cityExternalId;
        return this;
    }

    public EventUpdateDtoTestBuilder exactAddress(String exactAddress) {
        this.exactAddress = exactAddress;
        return this;
    }

    public EventUpdateDtoTestBuilder tags(Set<String> tags) {
        this.tags = tags == null ? null : new HashSet<>(tags);
        return this;
    }


    public EventUpdateDtoTestBuilder maxAttendees(Integer maxAttendees) {
        this.maxAttendees = maxAttendees;
        return this;
    }

    public EventUpdateDto build() {
        return EventUpdateDto.builder()
                .name(name)
                .shortDescription(shortDescription)
                .longDescription(longDescription)
                .eventStartDate(eventStartDate)
                .cityExternalId(cityExternalId)
                .exactAddress(exactAddress)
                .tags(tags == null ? null : new HashSet<>(tags))
                .maxAttendees(maxAttendees)
                .build();
    }
}
