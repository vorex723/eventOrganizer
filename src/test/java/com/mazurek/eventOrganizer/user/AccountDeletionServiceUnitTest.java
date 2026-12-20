package com.mazurek.eventOrganizer.user;

import com.mazurek.eventOrganizer.testData.builders.DeleteCurrentUserDtoTestBuilder;
import com.mazurek.eventOrganizer.auth.AuthenticationService;
import com.mazurek.eventOrganizer.conversation.participant.ConversationParticipantRepository;
import com.mazurek.eventOrganizer.event.Event;
import com.mazurek.eventOrganizer.event.EventRepository;
import com.mazurek.eventOrganizer.event.EventStatus;
import com.mazurek.eventOrganizer.exception.user.InvalidPasswordException;
import com.mazurek.eventOrganizer.notification.service.NotificationCommandService;
import com.mazurek.eventOrganizer.testData.builders.UserTestBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.util.List;

import static com.mazurek.eventOrganizer.testData.TestConstants.EventConstants.FIRST_EVENT_ID;
import static com.mazurek.eventOrganizer.testData.TestConstants.EventConstants.FIRST_EVENT_NAME;
import static com.mazurek.eventOrganizer.testData.TestConstants.TimeConstants.NOW;
import static com.mazurek.eventOrganizer.testData.TestConstants.UserConstants.USER_PASSWORD;
import static com.mazurek.eventOrganizer.testData.TestConstants.UserConstants.WRONG_USER_PASSWORD;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountDeletionService unit tests:")
class AccountDeletionServiceUnitTest {

    @Mock private AuthenticationService authenticationService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EventRepository eventRepository;
    @Mock private ConversationParticipantRepository conversationParticipantRepository;
    @Mock private NotificationCommandService notificationCommandService;
    @Mock private UserRepository userRepository;
    @Mock private Clock clock;
    @Mock private Event attendedEvent;
    @Mock private Event pastOwnedEvent;
    @Mock private Event upcomingOwnedEvent;
    @Mock private Event alreadyCancelledOwnedEvent;

    private AccountDeletionService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new AccountDeletionService(
                authenticationService,
                passwordEncoder,
                eventRepository,
                conversationParticipantRepository,
                notificationCommandService,
                userRepository,
                clock
        );
        user = UserTestBuilder.firstUser().build();
    }

    @Test
    @DisplayName("When password is wrong should reject deletion without changing account data")
    void whenPasswordIsWrongShouldRejectDeletionWithoutChangingAccountData() {
        when(authenticationService.getCurrentUser()).thenReturn(user);
        when(passwordEncoder.matches(WRONG_USER_PASSWORD, user.getPassword())).thenReturn(false);

        assertThatThrownBy(() -> service.deleteCurrentUser(new DeleteCurrentUserDtoTestBuilder().password(WRONG_USER_PASSWORD).build()))
                .isInstanceOf(InvalidPasswordException.class);

        verifyNoInteractions(
                eventRepository,
                conversationParticipantRepository,
                notificationCommandService,
                userRepository,
                clock
        );
    }

    @Test
    @DisplayName("When deleting account should cancel upcoming events, notify attendees and detach past events")
    void whenDeletingAccountShouldCancelUpcomingEventsAndDetachPastEvents() {
        when(authenticationService.getCurrentUser()).thenReturn(user);
        when(passwordEncoder.matches(USER_PASSWORD, user.getPassword())).thenReturn(true);
        when(clock.instant()).thenReturn(NOW);
        when(eventRepository.findAllAttendedByUserIdForUpdate(user.getId())).thenReturn(List.of(attendedEvent));
        when(eventRepository.findAllOwnedByUserIdForUpdate(user.getId()))
                .thenReturn(List.of(pastOwnedEvent, upcomingOwnedEvent));
        when(pastOwnedEvent.hadPlace(NOW)).thenReturn(true);
        when(upcomingOwnedEvent.hadPlace(NOW)).thenReturn(false);
        when(upcomingOwnedEvent.isCancelled()).thenReturn(false);
        when(upcomingOwnedEvent.getId()).thenReturn(FIRST_EVENT_ID);
        when(upcomingOwnedEvent.getName()).thenReturn(FIRST_EVENT_NAME);
        when(eventRepository.findAttendeeIdsByEventId(FIRST_EVENT_ID)).thenReturn(List.of(user.getId()));

        service.deleteCurrentUser(new DeleteCurrentUserDtoTestBuilder().password(USER_PASSWORD).build());

        verify(attendedEvent).removeAttendee(user);
        verify(pastOwnedEvent).setOwner(null);
        verify(upcomingOwnedEvent).cancel(NOW);
        verify(upcomingOwnedEvent).setOwner(null);
        verify(notificationCommandService).notifyEventCancelled(
                FIRST_EVENT_ID, List.of(user.getId()), FIRST_EVENT_NAME);
        verify(eventRepository, never()).deleteAll(org.mockito.ArgumentMatchers.anyList());
        verify(conversationParticipantRepository).markGroupParticipantsLeftByUserId(user.getId(), NOW);

        InOrder persistenceOrder = inOrder(eventRepository, conversationParticipantRepository, userRepository);
        persistenceOrder.verify(eventRepository).flush();
        persistenceOrder.verify(conversationParticipantRepository).flush();
        persistenceOrder.verify(userRepository).delete(user);
        persistenceOrder.verify(userRepository).flush();
    }

    @Test
    @DisplayName("When deleting account with already cancelled upcoming event should detach it without re-notifying")
    void whenDeletingAccountWithAlreadyCancelledUpcomingEventShouldDetachWithoutNotifying() {
        when(authenticationService.getCurrentUser()).thenReturn(user);
        when(passwordEncoder.matches(USER_PASSWORD, user.getPassword())).thenReturn(true);
        when(clock.instant()).thenReturn(NOW);
        when(eventRepository.findAllAttendedByUserIdForUpdate(user.getId())).thenReturn(List.of());
        when(eventRepository.findAllOwnedByUserIdForUpdate(user.getId()))
                .thenReturn(List.of(alreadyCancelledOwnedEvent));
        when(alreadyCancelledOwnedEvent.hadPlace(NOW)).thenReturn(false);
        when(alreadyCancelledOwnedEvent.isCancelled()).thenReturn(true);

        service.deleteCurrentUser(new DeleteCurrentUserDtoTestBuilder().password(USER_PASSWORD).build());

        verify(alreadyCancelledOwnedEvent, never()).cancel(NOW);
        verify(alreadyCancelledOwnedEvent).setOwner(null);
        verifyNoInteractions(notificationCommandService);
        verify(userRepository).delete(user);
    }

    @Test
    @DisplayName("When deleting account without upcoming events should only detach past events")
    void whenDeletingAccountWithoutUpcomingEventsShouldOnlyDetachPastEvents() {
        when(authenticationService.getCurrentUser()).thenReturn(user);
        when(passwordEncoder.matches(USER_PASSWORD, user.getPassword())).thenReturn(true);
        when(clock.instant()).thenReturn(NOW);
        when(eventRepository.findAllAttendedByUserIdForUpdate(user.getId())).thenReturn(List.of());
        when(eventRepository.findAllOwnedByUserIdForUpdate(user.getId())).thenReturn(List.of(pastOwnedEvent));
        when(pastOwnedEvent.hadPlace(NOW)).thenReturn(true);

        service.deleteCurrentUser(new DeleteCurrentUserDtoTestBuilder().password(USER_PASSWORD).build());

        verify(pastOwnedEvent).setOwner(null);
        verifyNoInteractions(notificationCommandService);
        verify(eventRepository, never()).deleteAll(org.mockito.ArgumentMatchers.anyList());
        verify(userRepository).delete(user);
    }
}
