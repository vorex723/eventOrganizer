package com.mazurek.eventOrganizer.user;

import com.mazurek.eventOrganizer.auth.AuthenticationService;
import com.mazurek.eventOrganizer.conversation.participant.ConversationParticipantRepository;
import com.mazurek.eventOrganizer.event.Event;
import com.mazurek.eventOrganizer.event.EventRepository;
import com.mazurek.eventOrganizer.exception.user.InvalidPasswordException;
import com.mazurek.eventOrganizer.notification.service.NotificationCommandService;
import com.mazurek.eventOrganizer.user.dto.DeleteCurrentUserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountDeletionService {

    private final AuthenticationService authenticationService;
    private final PasswordEncoder passwordEncoder;
    private final EventRepository eventRepository;
    private final ConversationParticipantRepository conversationParticipantRepository;
    private final NotificationCommandService notificationCommandService;
    private final UserRepository userRepository;
    private final Clock clock;

    @Transactional
    public void deleteCurrentUser(DeleteCurrentUserDto request) {
        User user = authenticationService.getCurrentUser();
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new InvalidPasswordException();
        }

        UUID userId = user.getId();
        Instant deletedAt = clock.instant();

        removeEventAttendance(user);
        cancelOwnedUpcomingEventsAndDetachPastEvents(userId, deletedAt);
        conversationParticipantRepository.markGroupParticipantsLeftByUserId(userId, deletedAt);

        eventRepository.flush();
        conversationParticipantRepository.flush();
        userRepository.delete(user);
        userRepository.flush();
    }

    private void removeEventAttendance(User user) {
        eventRepository.findAllAttendedByUserIdForUpdate(user.getId())
                .forEach(event -> event.removeAttendee(user));
    }

    private void cancelOwnedUpcomingEventsAndDetachPastEvents(UUID userId, Instant deletedAt) {
        List<Event> ownedEvents = eventRepository.findAllOwnedByUserIdForUpdate(userId);

        ownedEvents.stream()
                .filter(event -> !event.hadPlace(deletedAt))
                .forEach(event -> {
                    if (!event.isCancelled()) {
                        List<UUID> notificationRecipientIds = eventRepository.findAttendeeIdsByEventId(event.getId());
                        String eventName = event.getName();
                        event.cancel(deletedAt);
                        notificationCommandService.notifyEventCancelled(
                                event.getId(),
                                notificationRecipientIds,
                                eventName
                        );
                    }
                    event.setOwner(null);
                });

        ownedEvents.stream()
                .filter(event -> event.hadPlace(deletedAt))
                .forEach(event -> event.setOwner(null));
    }

}
