package com.mazurek.eventOrganizer.testData.builders;

import com.mazurek.eventOrganizer.city.City;
import com.mazurek.eventOrganizer.event.Event;
import com.mazurek.eventOrganizer.event.EventStatus;
import com.mazurek.eventOrganizer.user.User;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static com.mazurek.eventOrganizer.testData.TestConstants.*;

public class EventTestBuilder {

    private UUID id = EventConstants.FIRST_EVENT_ID;
    private String name = EventConstants.FIRST_EVENT_NAME;
    private String shortDescription = EventConstants.FIRST_EVENT_SHORT_DESC;
    private String longDescription = EventConstants.FIRST_EVENT_LONG_DESC;
    private String exactAddress = EventConstants.FIRST_EVENT_ADDRESS;
    private Instant createDate = TimeConstants.NOW;
    private Instant lastUpdate = TimeConstants.NOW;
    private Instant eventStartDate = TimeConstants.ONE_WEEK_FROM_NOW.truncatedTo(ChronoUnit.MINUTES);
    private Integer maxAttendees = EventConstants.DEFAULT_MAX_ATTENDEES;
    private int attendeeCount = EventConstants.DEFAULT_ATTENDEE_COUNT;
    private EventStatus status = EventStatus.SCHEDULED;
    private City city = CityTestBuilder.warsaw().build();
    private User owner = UserTestBuilder.firstUser().build();

    public static EventTestBuilder firstEvent() {
        return new EventTestBuilder()
                .id(EventConstants.FIRST_EVENT_ID)
                .name(EventConstants.FIRST_EVENT_NAME)
                .shortDescription(EventConstants.FIRST_EVENT_SHORT_DESC);
    }

    public static EventTestBuilder secondEvent() {
        return new EventTestBuilder()
                .id(EventConstants.SECOND_EVENT_ID)
                .name(EventConstants.SECOND_EVENT_NAME)
                .shortDescription(EventConstants.SECOND_EVENT_SHORT_DESC)
                .owner(UserTestBuilder.secondUser().build());
    }

    public static EventTestBuilder pastEvent() {
        return new EventTestBuilder()
                .id(EventConstants.PAST_EVENT_ID)
                .name(EventConstants.PAST_EVENT_NAME)
                .eventStartDate(TimeConstants.ONE_WEEK_AGO); // Already happened
    }

    public EventTestBuilder id(UUID id) {
        this.id = id;
        return this;
    }

    public EventTestBuilder name(String name) {
        this.name = name;
        return this;
    }

    public EventTestBuilder shortDescription(String shortDescription) {
        this.shortDescription = shortDescription;
        return this;
    }

    public EventTestBuilder longDescription(String longDescription) {
        this.longDescription = longDescription;
        return this;
    }

    public EventTestBuilder eventStartDate(Instant eventStartDate) {
        this.eventStartDate = eventStartDate;
        return this;
    }

    public EventTestBuilder owner(User owner) {
        this.owner = owner;
        return this;
    }

    public EventTestBuilder city(City city) {
        this.city = city;
        return this;
    }

    public EventTestBuilder createDate(Instant createDate) {
        this.createDate = createDate;
        return this;
    }

    public EventTestBuilder maxAttendees(Integer maxAttendees) {
        this.maxAttendees = maxAttendees;
        return this;
    }

    public EventTestBuilder exactAddress(String exactAddress) {
        this.exactAddress = exactAddress;
        return this;
    }

    public EventTestBuilder lastUpdate(Instant lastUpdate) {
        this.lastUpdate = lastUpdate;
        return this;
    }

    public EventTestBuilder attendeeCount(int attendeeCount) {
        this.attendeeCount = attendeeCount;
        return this;
    }

    public EventTestBuilder status(EventStatus status) {
        this.status = status;
        return this;
    }

    public Event build() {
        return Event.builder()
                .id(id)
                .name(name)
                .shortDescription(shortDescription)
                .longDescription(longDescription)
                .exactAddress(exactAddress)
                .createDate(createDate)
                .lastUpdate(lastUpdate)
                .eventStartDate(eventStartDate)
                .maxAttendees(maxAttendees)
                .attendeeCount(attendeeCount)
                .status(status)
                .city(city)
                .owner(owner)
                .build();

    }
}
