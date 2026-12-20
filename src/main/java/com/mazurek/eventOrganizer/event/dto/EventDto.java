package com.mazurek.eventOrganizer.event.dto;

import com.mazurek.eventOrganizer.event.Event;
import com.mazurek.eventOrganizer.event.EventStatus;
import com.mazurek.eventOrganizer.tag.Tag;
import com.mazurek.eventOrganizer.user.dto.UserProfileDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class EventDto {

    private UUID id;
    private String name;
    private String shortDescription;
    private String longDescription;
    private String city;
    private UUID cityId;
    private String cityExternalId;
    private String exactAddress;
    @Builder.Default
    private Set<String> tags = new HashSet<>();
    private UserProfileDto owner;
    private int attendeeCount;
    private String timeZone;
    private Instant eventStartDate;
    private Integer maxAttendees;
    private Instant createDate;
    private Instant lastUpdate;
    private EventStatus status;

    public EventDto(Event event) {
        this.id = event.getId();
        this.name = event.getName();
        this.shortDescription = event.getShortDescription();
        this.longDescription = event.getLongDescription();
        this.city = event.getCity().getName();
        this.cityId = event.getCity().getId();
        this.cityExternalId = event.getCity().getExternalId();
        this.exactAddress = event.getExactAddress();
        this.tags = event.getTags().stream().map(Tag::getName).collect(Collectors.toSet());
        this.owner = event.getOwner() == null ? UserProfileDto.deletedUser() : new UserProfileDto(event.getOwner());
        this.attendeeCount = event.getAttendeeCount();
        this.eventStartDate = event.getEventStartDate();
        this.maxAttendees = event.getMaxAttendees();
        this.createDate = event.getCreateDate();
        this.lastUpdate = event.getLastUpdate();
        this.status = event.getStatus();
        this.timeZone = event.getCity().getTimeZoneId();
    }
}
