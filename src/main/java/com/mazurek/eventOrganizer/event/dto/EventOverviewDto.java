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
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventOverviewDto {
    private UUID id;
    private String name;
    private String city;
    private UUID cityId;
    private UserProfileDto owner;
    private String shortDescription;
    private String timeZone;
    private Instant eventStartDate;
    private Integer maxAttendees;
    private int attendeeCount;
    private List<String> tags;
    private EventStatus status;

    public EventOverviewDto(Event event) {
        this.id = event.getId();
        this.name = event.getName();
        this.city = event.getCity().getName();
        this.cityId = event.getCity().getId();
        this.owner = event.getOwner() == null ? UserProfileDto.deletedUser() : new UserProfileDto(event.getOwner());
        this.shortDescription = event.getShortDescription();
        this.timeZone = event.getCity().getTimeZoneId();
        this.eventStartDate = event.getEventStartDate();
        this.maxAttendees = event.getMaxAttendees();
        this.attendeeCount = event.getAttendeeCount();
        this.tags = event.getTags().stream().map(Tag::getName).toList();
        this.status = event.getStatus();
    }
}
