package com.mazurek.eventOrganizer.event;

import com.mazurek.eventOrganizer.auth.AuthenticationService;
import com.mazurek.eventOrganizer.city.City;
import com.mazurek.eventOrganizer.city.CityService;
import com.mazurek.eventOrganizer.common.PaginationUtils;
import com.mazurek.eventOrganizer.config.properties.PaginationProperties;
import com.mazurek.eventOrganizer.event.dto.EventCreateDto;
import com.mazurek.eventOrganizer.event.dto.EventAttendeePageDto;
import com.mazurek.eventOrganizer.event.dto.EventDto;
import com.mazurek.eventOrganizer.event.dto.EventOverviewPageDto;
import com.mazurek.eventOrganizer.event.dto.EventUpdateDto;
import com.mazurek.eventOrganizer.exception.event.*;
import com.mazurek.eventOrganizer.notification.service.NotificationCommandService;
import com.mazurek.eventOrganizer.tag.Tag;
import com.mazurek.eventOrganizer.tag.TagService;
import com.mazurek.eventOrganizer.user.User;
import com.mazurek.eventOrganizer.user.UserRepository;
import com.mazurek.eventOrganizer.exception.user.UserNotFoundException;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final NotificationCommandService notificationCommandService;
    private final AuthenticationService authenticationService;
    private final CityService cityService;
    private final TagService tagService;
    private final PaginationProperties paginationProperties;
    private final Clock clock;

    @Override
    @Transactional
    public EventOverviewPageDto getEvents(int pageNumber, boolean upcomingEventsOnly) {
        PaginationUtils.requireValidPageNumber(pageNumber);
        PageRequest pageRequest = eventPageRequest(pageNumber, Sort.Direction.ASC);
        if (upcomingEventsOnly)
            return new EventOverviewPageDto(eventRepository.findByStatusAndEventStartDateGreaterThan(EventStatus.SCHEDULED, clock.instant(), pageRequest));

        return new EventOverviewPageDto(eventRepository.findByStatus(EventStatus.SCHEDULED, pageRequest));
    }

    @Override
    @Transactional
    public EventDto getEventById(UUID id) {
        Event event = eventRepository.findById(id).orElseThrow(EventNotFoundException::new);
        return new EventDto(event);
    }

    @Override
    @Transactional(readOnly = true)
    public EventAttendeePageDto getEventAttendees(UUID eventId, int pageNumber) {
        PaginationUtils.requireValidPageNumber(pageNumber);
        if (!eventRepository.existsById(eventId))
            throw new EventNotFoundException();

        UUID currentUserId = authenticationService.getCurrentUserId();
        if (!eventRepository.isUserAttendeeOrOwner(currentUserId, eventId))
            throw new NotEventAttendeeException();

        PageRequest pageRequest = PaginationUtils.pageRequest(
                pageNumber,
                paginationProperties.getDefaultPageSize(),
                Sort.unsorted()
        );
        return new EventAttendeePageDto(eventRepository.findAttendeesByEventId(eventId, pageRequest));
    }

    @Override
    @Transactional
    public EventOverviewPageDto getUserEventsByUserId(UUID id, int pageNumber, boolean upcomingEventsOnly) {
        PaginationUtils.requireValidPageNumber(pageNumber);
        userRepository.findById(id).orElseThrow(UserNotFoundException::new);
        Instant now = clock.instant();
        PageRequest pageRequest = eventPageRequest(pageNumber, Sort.Direction.DESC);
        if (upcomingEventsOnly)
            return new EventOverviewPageDto(eventRepository.findUpcomingEventsByOwnerId(id, now, EventStatus.SCHEDULED, pageRequest));

        return new EventOverviewPageDto(eventRepository.findByOwnerId(id, pageRequest));
    }

    @Override
    @Transactional
    public EventOverviewPageDto getCurrentUserAttendingEvents(int pageNumber, boolean upcomingEventsOnly) {
        PaginationUtils.requireValidPageNumber(pageNumber);
        UUID userId = authenticationService.getCurrentUserId();
        Instant now = clock.instant();
        PageRequest pageRequest = eventPageRequest(pageNumber, Sort.Direction.DESC);
        if (upcomingEventsOnly)
            return new EventOverviewPageDto(eventRepository.findUpcomingUserAttendingEventsByUserId(userId, now, EventStatus.SCHEDULED, pageRequest));

        return new EventOverviewPageDto(eventRepository.findUserAttendingEventsByUserId(userId, pageRequest));
    }

    @Override
    @Transactional(readOnly = true)
    public EventOverviewPageDto getCityEventsByCityId(UUID cityId, int pageNumber, boolean upcomingEventsOnly) {
        PaginationUtils.requireValidPageNumber(pageNumber);
        City city = cityService.getCityByIdOrThrow(cityId);
        PageRequest pageRequest = eventPageRequest(pageNumber, Sort.Direction.ASC);
        if (upcomingEventsOnly)
            return new EventOverviewPageDto(eventRepository.findByCityIdAndStatusAndEventStartDateGreaterThan(city.getId(), EventStatus.SCHEDULED, clock.instant(), pageRequest));

        return new EventOverviewPageDto(eventRepository.findByCityIdAndStatus(city.getId(), EventStatus.SCHEDULED, pageRequest));
    }

    @Override
    @Transactional(readOnly = true)
    public EventOverviewPageDto getTagEventsByTagName(String tagName, int pageNumber, boolean upcomingEventsOnly) {
        PaginationUtils.requireValidPageNumber(pageNumber);
        Tag tag = tagService.getTagByNameOrThrow(tagName);
        PageRequest pageRequest = eventPageRequest(pageNumber, Sort.Direction.ASC);
        if (upcomingEventsOnly)
            return new EventOverviewPageDto(eventRepository.findByTagIdAndStatusAndEventStartDateGreaterThan(tag.getId(), EventStatus.SCHEDULED, clock.instant(), pageRequest));

        return new EventOverviewPageDto(eventRepository.findByTagIdAndStatus(tag.getId(), EventStatus.SCHEDULED, pageRequest));
    }


    @Override
    @Transactional
    public EventDto createEvent(EventCreateDto eventCreateDto) {

        User eventOwner = authenticationService.getCurrentUser();
        City city = cityService.resolve(eventCreateDto.getCityExternalId());
        Set<Tag> tags = tagService.getTagsByNames(eventCreateDto.getTags());

        Instant createDateTime = clock.instant();
        Event newEvent = Event.builder()
                .name(eventCreateDto.getName())
                .shortDescription(eventCreateDto.getShortDescription())
                .longDescription(eventCreateDto.getLongDescription())
                .createDate(createDateTime)
                .lastUpdate(createDateTime)
                .eventStartDate(eventCreateDto.getEventStartDate().truncatedTo(ChronoUnit.MINUTES))
                .maxAttendees(eventCreateDto.getMaxAttendees())
                .exactAddress(eventCreateDto.getExactAddress())
                .build();

        newEvent.setOwner(eventOwner);
        newEvent.setCity(city);
        newEvent.setTags(tags);

        return new EventDto(eventRepository.save(newEvent));
    }

    @Override
    @Transactional
    public EventDto updateEvent(EventUpdateDto updatedEventDto, UUID eventId) throws RuntimeException {
        Event storedEvent = eventRepository.findByIdForUpdate(eventId).orElseThrow(EventNotFoundException::new);
        Instant now = clock.instant();

        requireEventNotAlreadyStarted(storedEvent, now);
        if (!storedEvent.getOwner().equals(authenticationService.getCurrentUser()))
            throw new NotEventOwnerException();
        requireEventNotCancelled(storedEvent);

        Instant newStart = updatedEventDto.getEventStartDate().truncatedTo(ChronoUnit.MINUTES);
        boolean startDateChanged = !newStart.equals(storedEvent.getEventStartDate());
        if (startDateChanged && !newStart.isAfter(now.truncatedTo(ChronoUnit.MINUTES).plus(48, ChronoUnit.HOURS)))
            throw new EventStartDateTooSoonException();

        storedEvent.setName(updatedEventDto.getName());
        storedEvent.setShortDescription(updatedEventDto.getShortDescription());
        storedEvent.setLongDescription(updatedEventDto.getLongDescription());
        storedEvent.setExactAddress(updatedEventDto.getExactAddress());
        if (updatedEventDto.getMaxAttendees() != null
                && updatedEventDto.getMaxAttendees() < storedEvent.getAttendeeCount())
            throw new EventCapacityTooSmallException();

        storedEvent.setEventStartDate(newStart);
        storedEvent.setMaxAttendees(updatedEventDto.getMaxAttendees());
        storedEvent.setLastUpdate(now);
        storedEvent.setCity(cityService.resolve(updatedEventDto.getCityExternalId()));

        Set<Tag> tags = tagService.getTagsByNames(updatedEventDto.getTags());
        storedEvent.setTags(tags);

        eventRepository.save(storedEvent);

        List<UUID> notificationRecipientIds = eventRepository.findAttendeeIdsByEventId(eventId);

        notificationCommandService.notifyEventUpdated(
                eventId,
                notificationRecipientIds,
                storedEvent.getName()
        );

        return new EventDto(storedEvent);
    }


    @Override
    @Transactional
    public void addAttendeeToEvent(UUID eventId) throws RuntimeException {

        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(EventNotFoundException::new);

        requireEventNotAlreadyStarted(event, clock.instant());
        requireEventNotCancelled(event);
        User attendee = authenticationService.getCurrentUser();

        if (event.getOwner().equals(attendee))
            throw new EventOwnerAlreadyAttendsEventException();

        if (event.isUserAttendeeOrOwner(attendee))
            throw new AlreadyAttendingEventException();

        if (event.getMaxAttendees() != null && event.getAttendeeCount() >= event.getMaxAttendees())
            throw new EventCapacityReachedException();

        event.addAttendee(attendee);
        eventRepository.save(event);

    }

    @Override
    @Transactional
    public void removeAttendeeFromEvent(UUID eventId) {

        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow(EventNotFoundException::new);

        requireEventNotAlreadyStarted(event, clock.instant());
        requireEventNotCancelled(event);
        User attendee = authenticationService.getCurrentUser();

        if (event.getOwner().equals(attendee))
            throw new EventOwnerMustAttendEventException();

        if (!event.isUserAttendeeOrOwner(attendee))
            throw new NotEventAttendeeException();

        event.removeAttendee(attendee);

        eventRepository.save(event);
    }

    @Override
    @Transactional
    public void cancelEvent(UUID eventId) {
        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow(EventNotFoundException::new);
        Instant now = clock.instant();

        requireEventNotAlreadyStarted(event, now);
        if (!event.getOwner().equals(authenticationService.getCurrentUser()))
            throw new NotEventOwnerException();
        requireEventNotCancelled(event);

        List<UUID> notificationRecipientIds = eventRepository.findAttendeeIdsByEventId(eventId);
        String eventName = event.getName();

        event.cancel(now);
        eventRepository.save(event);

        notificationCommandService.notifyEventCancelled(
                eventId,
                notificationRecipientIds,
                eventName
        );
    }

    private PageRequest eventPageRequest(int pageNumber, Sort.Direction direction) {
        Sort sort = Sort.by(direction, "eventStartDate").and(Sort.by(direction, "id"));
        return PaginationUtils.pageRequest(pageNumber, paginationProperties.getDefaultPageSize(), sort);
    }

    private void requireEventNotAlreadyStarted(Event event, Instant now) {
        if (event.hadPlace(now))
            throw new EventAlreadyHadPlaceException();
    }

    private void requireEventNotCancelled(Event event) {
        if (event.isCancelled())
            throw new EventAlreadyCancelledException();
    }

}
