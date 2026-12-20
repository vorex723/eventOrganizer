package com.mazurek.eventOrganizer.thread;

import com.mazurek.eventOrganizer.auth.AuthenticationService;
import com.mazurek.eventOrganizer.city.City;
import com.mazurek.eventOrganizer.common.SortDirection;
import com.mazurek.eventOrganizer.config.properties.PaginationProperties;
import com.mazurek.eventOrganizer.event.Event;
import com.mazurek.eventOrganizer.event.EventRepository;
import com.mazurek.eventOrganizer.exception.common.InvalidPageNumberException;
import com.mazurek.eventOrganizer.exception.event.EventNotFoundException;
import com.mazurek.eventOrganizer.exception.event.NotEventAttendeeException;
import com.mazurek.eventOrganizer.exception.thread.NotThreadOwnerException;
import com.mazurek.eventOrganizer.exception.thread.ThreadNotFoundInEventException;
import com.mazurek.eventOrganizer.notification.service.NotificationCommandService;
import com.mazurek.eventOrganizer.testData.builders.*;
import com.mazurek.eventOrganizer.testData.builders.dto.ThreadCreateDtoTestBuilder;
import com.mazurek.eventOrganizer.thread.dto.ThreadCreateDto;
import com.mazurek.eventOrganizer.thread.dto.ThreadDto;
import com.mazurek.eventOrganizer.thread.dto.ThreadOverviewDto;
import com.mazurek.eventOrganizer.thread.dto.ThreadOverviewPageDto;
import com.mazurek.eventOrganizer.user.User;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static com.mazurek.eventOrganizer.testData.TestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ThreadService unit tests:")
public class ThreadServiceImplUnitTest {

    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private NotificationCommandService notificationCommandService;
    @Mock
    private EventRepository eventRepository;
    @Mock
    private ThreadRepository threadRepository;
    private final Clock clock = TimeConstants.FIXED_CLOCK;
    @Mock
    private PaginationProperties paginationProperties;

    private ThreadServiceImpl threadService;

    private User firstUser;
    private User secondUser;
    private Event event;
    private Optional<Event> eventOptional;
    private City cityWarsaw;
    private Thread thread;
    private Optional<Thread> threadOptional;

    @BeforeEach
    void setUp() {
        threadService = new ThreadServiceImpl(
                authenticationService,
                notificationCommandService,
                threadRepository,
                eventRepository,
                clock,
                paginationProperties
        );
        cityWarsaw = CityTestBuilder.warsaw().build();

        firstUser = UserTestBuilder.firstUser().homeCity(cityWarsaw).build();
        secondUser = UserTestBuilder.secondUser().homeCity(cityWarsaw).build();

        event = EventTestBuilder
                .firstEvent()
                .owner(firstUser)
                .city(cityWarsaw)
                .build();

        eventOptional = Optional.of(event);

        event.addAttendee(secondUser);

        thread = ThreadTestBuilder.firstThread().owner(firstUser).event(event).lastUpdate(TimeConstants.ONE_HOUR_AGO).build();
        threadOptional = Optional.of(thread);
    }

    @Nested
    @DisplayName("Create thread tests:")
    class ThreadCreateTests {

        private ThreadCreateDto threadCreateDto;

        @BeforeEach
        void setUp() {
            threadCreateDto = ThreadCreateDtoTestBuilder.firstThread().build();
        }

        private void setupSuccessfulThreadCreateMocks() {
            when(eventRepository.findById(EventConstants.FIRST_EVENT_ID)).thenReturn(eventOptional);
            when(authenticationService.getCurrentUser()).thenReturn(firstUser);
            when(eventRepository.isUserAttendeeOrOwner(firstUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(eventRepository.findAttendeeIdsByEventId(EventConstants.FIRST_EVENT_ID)).thenReturn(List.of(secondUser.getId()));
            when(threadRepository.save(any(Thread.class))).thenAnswer(invocation -> {
                Thread createdThread = invocation.getArgument(0);
                createdThread.setId(ThreadConstants.FIRST_THREAD_ID);
                return createdThread;
            });
        }

        @Test
        @DisplayName("When creating thread should load event from database")
        public void whenCreatingThreadShouldLoadEventFromDatabase() {
            setupSuccessfulThreadCreateMocks();

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            verify(eventRepository, times(1)).findById(EventConstants.FIRST_EVENT_ID);
        }

        @Test
        @DisplayName("When creating thread should throw EventNotFoundException if event with given id is not present")
        public void whenCreatingThreadShouldThrowEventNotFoundExceptionIfEventWithGivenIdIsNotPresent() {
            when(eventRepository.findById(EventConstants.FIRST_EVENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID))
                    .isInstanceOf(EventNotFoundException.class);

            verify(threadRepository, never()).save(any(Thread.class));
            verify(eventRepository, never()).save(any(Event.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When creating thread should get performing user from authentication service")
        public void whenCreatingThreadShouldGetPerformingUserFromAuthenticationService() {
            setupSuccessfulThreadCreateMocks();

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            verify(authenticationService, times(1)).getCurrentUser();
        }

        @Test
        @DisplayName("When creating thread should throw NotEventAttendeeException if user is not attending event")
        public void whenCreatingThreadShouldThrowNotEventAttendeeExceptionIfUserIsNotAttendingEvent() {
            when(eventRepository.findById(EventConstants.FIRST_EVENT_ID)).thenReturn(eventOptional);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(false);

            assertThatThrownBy(() -> threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID))
                    .isInstanceOf(NotEventAttendeeException.class);

            verify(threadRepository, never()).save(any(Thread.class));
            verify(eventRepository, never()).save(any(Event.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When creating thread should save new thread with correct data")
        public void whenCreatingThreadShouldSaveNewThreadWithCorrectData() {
            setupSuccessfulThreadCreateMocks();
            ArgumentCaptor<Thread> threadArgumentCaptor = ArgumentCaptor.forClass(Thread.class);

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            verify(threadRepository, times(1)).save(threadArgumentCaptor.capture());
            Thread capturedThread = threadArgumentCaptor.getValue();

            assertThat(capturedThread).as("Expected capturedThread before field assertions").isNotNull();
            assertThat(capturedThread.getOwner()).as("Expected mapped relationship before dereference").isNotNull();
            assertThat(capturedThread.getEvent()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(capturedThread.getName()).isEqualTo(threadCreateDto.getName());
                softly.assertThat(capturedThread.getContent()).isEqualTo(threadCreateDto.getContent());
                softly.assertThat(capturedThread.getOwner()).isEqualTo(firstUser);
                softly.assertThat(capturedThread.getEvent()).isEqualTo(event);
                softly.assertThat(capturedThread.getReplies()).isNotNull().isEmpty();
                softly.assertThat(capturedThread.getEditCount()).isZero();
                softly.assertThat(capturedThread.getReplyCount()).isZero();
                softly.assertThat(capturedThread.getCreateDate()).isEqualTo(TimeConstants.NOW);
                softly.assertThat(capturedThread.getLastUpdate()).isEqualTo(TimeConstants.NOW);
                softly.assertThat(capturedThread.getLastActivity()).isEqualTo(TimeConstants.NOW);
                softly.assertThat(capturedThread.getCreateDate()).isEqualTo(capturedThread.getLastUpdate());
            });
        }

        @Test
        @DisplayName("When creating thread should not modify the event collection or save event")
        public void whenCreatingThreadShouldNotModifyEventCollectionOrSaveEvent() {
            setupSuccessfulThreadCreateMocks();

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            assertThat(event.getThreads()).isEmpty();
            verify(eventRepository, never()).save(any(Event.class));
        }

        @Test
        @DisplayName("When creating thread should persist the owner reference on the thread")
        public void whenCreatingThreadShouldPersistOwnerReference() {
            setupSuccessfulThreadCreateMocks();

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            ArgumentCaptor<Thread> captor = ArgumentCaptor.forClass(Thread.class);
            verify(threadRepository).save(captor.capture());
            assertThat(captor.getValue().getOwner()).isSameAs(firstUser);
        }

        @Test
        @DisplayName("When creating thread should return thread dto with correct data")
        public void whenCreatingThreadShouldReturnDtoWithCorrectData() {
            setupSuccessfulThreadCreateMocks();

            ThreadDto output = threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            assertThat(output).as("Expected output before field assertions").isNotNull();
            assertThat(output.getOwner()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(output.getId()).isEqualTo(ThreadConstants.FIRST_THREAD_ID);
                softly.assertThat(output.getName()).isEqualTo(ThreadConstants.FIRST_THREAD_NAME);
                softly.assertThat(output.getContent()).isEqualTo(ThreadConstants.FIRST_THREAD_CONTENT);
                softly.assertThat(output.getEditCounter()).isZero();
                softly.assertThat(output.getOwner().getId()).isEqualTo(UserConstants.FIRST_USER_ID);
            });
        }

        @Test
        @DisplayName("When event owner creates thread should notify event attendees")
        void whenEventOwnerCreatesThreadShouldNotifyEventAttendees() {
            setupSuccessfulThreadCreateMocks();

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            verify(notificationCommandService).notifyNewEventThread(
                    EventConstants.FIRST_EVENT_ID,
                    ThreadConstants.FIRST_THREAD_ID,
                    List.of(secondUser.getId()),
                    firstUser.getFullName()
            );
        }

        @Test
        @DisplayName("When owner creates a thread without attendees should have no notification recipients")
        void whenOwnerCreatesThreadWithoutAttendeesShouldHaveNoRecipients() {
            setupSuccessfulThreadCreateMocks();
            when(eventRepository.findAttendeeIdsByEventId(EventConstants.FIRST_EVENT_ID)).thenReturn(List.of());

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            verify(notificationCommandService).notifyNewEventThread(EventConstants.FIRST_EVENT_ID,
                    ThreadConstants.FIRST_THREAD_ID, List.of(), firstUser.getFullName());
        }

        @Test
        @DisplayName("Thread notification recipients should exclude the author and contain no duplicates")
        void whenCreatingThreadShouldExcludeAuthorAndDuplicateRecipients() {
            setupSuccessfulThreadCreateMocks();
            when(eventRepository.findAttendeeIdsByEventId(EventConstants.FIRST_EVENT_ID))
                    .thenReturn(List.of(firstUser.getId(), secondUser.getId(), secondUser.getId()));

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            verify(notificationCommandService).notifyNewEventThread(EventConstants.FIRST_EVENT_ID,
                    ThreadConstants.FIRST_THREAD_ID, List.of(secondUser.getId()), firstUser.getFullName());
        }

        @Test
        @DisplayName("When attendee creates thread in ownerless event should succeed and notify attendees except the author")
        void whenAttendeeCreatesThreadInOwnerlessEventShouldNotifyAttendeesExceptAuthor() {
            event.setOwner(null);
            Thread savedThread = ThreadTestBuilder.firstThread()
                    .owner(secondUser)
                    .event(event)
                    .build();
            when(eventRepository.findById(EventConstants.FIRST_EVENT_ID)).thenReturn(eventOptional);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(eventRepository.findAttendeeIdsByEventId(EventConstants.FIRST_EVENT_ID))
                    .thenReturn(List.of(firstUser.getId(), secondUser.getId()));
            when(threadRepository.save(any(Thread.class))).thenReturn(savedThread);

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            verify(notificationCommandService, times(1)).notifyNewEventThread(
                    EventConstants.FIRST_EVENT_ID,
                    ThreadConstants.FIRST_THREAD_ID,
                    List.of(firstUser.getId()),
                    secondUser.getFullName()
            );
        }

        @Test
        @DisplayName("When event attendee creates thread should notify event owner and exclude creator")
        void whenEventAttendeeCreatesThreadShouldNotifyEventOwnerAndExcludeCreator() {
            Thread savedThread = ThreadTestBuilder.firstThread()
                    .owner(secondUser)
                    .event(event)
                    .build();
            when(eventRepository.findById(EventConstants.FIRST_EVENT_ID)).thenReturn(eventOptional);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(eventRepository.findAttendeeIdsByEventId(EventConstants.FIRST_EVENT_ID)).thenReturn(List.of(secondUser.getId()));
            when(threadRepository.save(any(Thread.class))).thenReturn(savedThread);

            threadService.createThreadInEvent(threadCreateDto, EventConstants.FIRST_EVENT_ID);

            verify(notificationCommandService).notifyNewEventThread(
                    EventConstants.FIRST_EVENT_ID,
                    ThreadConstants.FIRST_THREAD_ID,
                    List.of(firstUser.getId()),
                    secondUser.getFullName()
            );
        }
    }


    @Nested
    @DisplayName("Update thread tests:")
    class ThreadUpdateTests {

        private ThreadCreateDto threadUpdateDto;

        @BeforeEach
        void setUp() {
            threadUpdateDto = ThreadCreateDtoTestBuilder.firstThreadUpdate().build();
        }

        private void setupSuccessfulThreadUpdateMocks() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(firstUser);
            when(eventRepository.isUserAttendeeOrOwner(firstUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(threadOptional);
            when(threadRepository.save(thread)).thenReturn(thread);
        }

        @Test
        @DisplayName("When updating thread should check event existence without loading it")
        public void whenUpdatingThreadShouldCheckEventExistenceWithoutLoadingIt() {
            setupSuccessfulThreadUpdateMocks();

            threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(eventRepository, times(1)).existsById(EventConstants.FIRST_EVENT_ID);
            verify(eventRepository, never()).findById(any(UUID.class));
        }

        @Test
        @DisplayName("When updating thread should throw EventNotFoundException if there is no event with given id")
        public void whenUpdatingThreadShouldThrowEventNotFoundExceptionIfThereIsNoEventWithGivenId() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(false);

            var beforeEntity = List.of(thread.getName(), thread.getContent(), thread.getEditCount(), thread.getReplyCount(), thread.getCreateDate(), thread.getLastUpdate(), thread.getLastActivity(), thread.getEvent().getId(), thread.getOwner().getId());

            assertThatThrownBy(() -> threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(EventNotFoundException.class);

            verify(threadRepository, never()).save(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
            assertThat(List.of(thread.getName(), thread.getContent(), thread.getEditCount(), thread.getReplyCount(), thread.getCreateDate(), thread.getLastUpdate(), thread.getLastActivity(), thread.getEvent().getId(), thread.getOwner().getId()))
                    .as("Rejected edit must preserve the in-memory entity as well as avoid save")
                    .isEqualTo(beforeEntity);
        }

        @Test
        @DisplayName("When updating thread should retrieve performing user from AuthenticationService")
        public void whenUpdatingThreadShouldRetrievePerformingUserFromAuthenticationService() {
            setupSuccessfulThreadUpdateMocks();

            threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(authenticationService, times(1)).getCurrentUser();
        }

        @Test
        @DisplayName("When updating thread should load thread by given id")
        public void whenUpdatingThreadShouldLoadThreadByGivenId() {
            setupSuccessfulThreadUpdateMocks();

            threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(threadRepository, times(1)).findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID);
        }

        @Test
        @DisplayName("When updating thread should throw ThreadNotFoundInEventException if there is no thread with given id")
        public void whenUpdatingThreadShouldThrowThreadNotFoundInEventExceptionIfThereIsNoThreadWithGivenId() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(firstUser);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(Optional.empty());

            var beforeEntity = List.of(thread.getName(), thread.getContent(), thread.getEditCount(), thread.getReplyCount(), thread.getCreateDate(), thread.getLastUpdate(), thread.getLastActivity(), thread.getEvent().getId(), thread.getOwner().getId());

            assertThatThrownBy(() -> threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(ThreadNotFoundInEventException.class);

            verify(threadRepository, never()).save(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
            assertThat(List.of(thread.getName(), thread.getContent(), thread.getEditCount(), thread.getReplyCount(), thread.getCreateDate(), thread.getLastUpdate(), thread.getLastActivity(), thread.getEvent().getId(), thread.getOwner().getId()))
                    .as("Rejected edit must preserve the in-memory entity as well as avoid save")
                    .isEqualTo(beforeEntity);
        }

        @Test
        @DisplayName("When updating thread should throw NotEventAttendeeException if performing user is not attending event")
        public void whenUpdatingThreadShouldThrowNotEventAttendeeExceptionIfPerformingUserIsNotAttendingEvent() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(false);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(threadOptional);

            var beforeEntity = List.of(thread.getName(), thread.getContent(), thread.getEditCount(), thread.getReplyCount(), thread.getCreateDate(), thread.getLastUpdate(), thread.getLastActivity(), thread.getEvent().getId(), thread.getOwner().getId());

            assertThatThrownBy(() -> threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(NotEventAttendeeException.class);

            verify(threadRepository, never()).save(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
            assertThat(List.of(thread.getName(), thread.getContent(), thread.getEditCount(), thread.getReplyCount(), thread.getCreateDate(), thread.getLastUpdate(), thread.getLastActivity(), thread.getEvent().getId(), thread.getOwner().getId()))
                    .as("Rejected edit must preserve the in-memory entity as well as avoid save")
                    .isEqualTo(beforeEntity);
        }

        @Test
        @DisplayName("When updating thread should throw NotThreadOwnerException if performing user does not own this thread")
        public void whenUpdatingThreadShouldThrowNotThreadOwnerExceptionIfPerformingUserDoesNotOwnThisThread() {
            thread.setOwner(secondUser);

            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(firstUser);
            when(eventRepository.isUserAttendeeOrOwner(firstUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(threadOptional);

            var beforeEntity = List.of(thread.getName(), thread.getContent(), thread.getEditCount(), thread.getReplyCount(), thread.getCreateDate(), thread.getLastUpdate(), thread.getLastActivity(), thread.getEvent().getId(), thread.getOwner().getId());

            assertThatThrownBy(() -> threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(NotThreadOwnerException.class);

            verify(threadRepository, never()).save(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
            assertThat(List.of(thread.getName(), thread.getContent(), thread.getEditCount(), thread.getReplyCount(), thread.getCreateDate(), thread.getLastUpdate(), thread.getLastActivity(), thread.getEvent().getId(), thread.getOwner().getId()))
                    .as("Rejected edit must preserve the in-memory entity as well as avoid save")
                    .isEqualTo(beforeEntity);
        }

        @Test
        @DisplayName("When updating thread should update name, content and editCounter of thread and save it")
        public void whenUpdatingThreadShouldUpdateNameContentAndEditCounterOfThread() {
            setupSuccessfulThreadUpdateMocks();
            var originalCreationDate = thread.getCreateDate();
            var originalOwner = thread.getOwner();
            var originalParent = thread.getEvent();
            var originalActivity = thread.getLastActivity();
            int originalReplyCount = thread.getReplyCount();

            int oldEditCounter = thread.getEditCount();

            threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(thread.getName()).isEqualTo(threadUpdateDto.getName());
                softly.assertThat(thread.getContent()).isEqualTo(threadUpdateDto.getContent());
                softly.assertThat(thread.getEditCount()).isEqualTo(oldEditCounter + 1);
            });

            verify(threadRepository, times(1)).save(thread);
            assertThat(thread.getCreateDate()).isEqualTo(originalCreationDate);
            assertThat(thread.getOwner()).isSameAs(originalOwner);
            assertThat(thread.getEvent()).isSameAs(originalParent);
            assertThat(thread.getLastActivity()).isEqualTo(originalActivity);
            assertThat(thread.getReplyCount()).isEqualTo(originalReplyCount);
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When updating thread should update lastUpdate field")
        public void whenUpdatingThreadShouldUpdateLastUpdateField() {
            setupSuccessfulThreadUpdateMocks();

            threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            assertThat(thread.getLastUpdate()).isEqualTo(TimeConstants.NOW);
        }

        @Test
        @DisplayName("When updating thread should return thread dto with correct data")
        public void whenUpdatingThreadShouldReturnDtoWithCorrectData() {
            setupSuccessfulThreadUpdateMocks();

            ThreadDto output = threadService.updateThreadInEvent(threadUpdateDto, EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            assertThat(output).as("Expected output before field assertions").isNotNull();
            assertThat(output.getOwner()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(output.getEventId()).isEqualTo(EventConstants.FIRST_EVENT_ID);
                softly.assertThat(output.getReplyCount()).isEqualTo(thread.getReplyCount());
                softly.assertThat(output.getCreateDate()).isEqualTo(thread.getCreateDate());
                softly.assertThat(output.getLastUpdate()).isEqualTo(thread.getLastUpdate());
                softly.assertThat(output.getId()).isEqualTo(ThreadConstants.FIRST_THREAD_ID);
                softly.assertThat(output.getName()).isEqualTo(threadUpdateDto.getName());
                softly.assertThat(output.getContent()).isEqualTo(threadUpdateDto.getContent());
                softly.assertThat(output.getEditCounter()).isEqualTo(1);
                softly.assertThat(output.getOwner().getId()).isEqualTo(UserConstants.FIRST_USER_ID);
            });
        }
    }

    @Nested
    @DisplayName("Get threads by event id")
    class GetThreadsByEventIdTests {

        private int pageNumber;
        private Page<Thread> pageZero;
        private Page<Thread> pageOne;
        private ThreadSortField threadSortField;
        private SortDirection sortDirection;

        @BeforeEach
        void setUp() {
            pageNumber = 0;
            threadSortField = ThreadSortField.LAST_ACTIVITY;
            sortDirection = SortDirection.DESC;
            PageRequest pageZeroRequest = preparePageRequest(PaginationConstants.PAGE_ZERO, threadSortField);
            PageRequest pageOneRequest = preparePageRequest(PaginationConstants.PAGE_ONE, threadSortField);

            pageZero = new PageImpl<>(
                    prepareThreadsForPage(PaginationConstants.TEN_ELEMENTS, firstUser),
                    pageZeroRequest,
                    PaginationConstants.TEN_ELEMENTS
            );
            pageOne = new PageImpl<>(
                    new ArrayList<>(),
                    pageOneRequest,
                    PaginationConstants.TEN_ELEMENTS
            );

        }

        private List<Thread> prepareThreadsForPage(int threadCount, User threadOwner) {
            return IntStream.range(0, threadCount)
                    .mapToObj(threadNumber ->
                            ThreadTestBuilder.randomThread()
                                    .name(ThreadConstants.THREAD_NAME_FOR_COUNTER + threadNumber)
                                    .owner(threadOwner)
                                    .build()
                    )
                    .toList();

        }

        private PageRequest preparePageRequest(int pageNumber, ThreadSortField sortField) {
            return PageRequest.of(
                    pageNumber,
                    PaginationConstants.DEFAULT_PAGE_SIZE,
                    Sort.by(sortField.getSortField()).descending().and(Sort.by("id")).descending()
            );
        }

        private void setupSuccessfulMocks() {
            when(paginationProperties.getDefaultPageSize()).thenReturn(PaginationConstants.DEFAULT_PAGE_SIZE);
            when(authenticationService.getCurrentUserId()).thenReturn(secondUser.getId());
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByEventId(any(UUID.class), any(Pageable.class))).thenReturn(pageZero);
        }

        @Test
        @DisplayName("When getting threads by event id should throw InvalidPageNumberException if page number is below zero")
        public void whenGettingThreadsByEventIdShouldThrowInvalidPageNumberExceptionIfPageNumberIsBelowZero() {
            pageNumber = -1;
            assertThatThrownBy(() -> threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection))
                    .isInstanceOf(InvalidPageNumberException.class);

            verify(authenticationService, never()).getCurrentUserId();
            verify(eventRepository, never()).existsById(any(UUID.class));
            verify(threadRepository, never()).findByEventId(any(UUID.class), any(Pageable.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When getting threads by event id should retrieve performing user ID from AuthenticationService")
        public void whenGettingThreadsByEventIdShouldRetrievePerformingUserId() {
            setupSuccessfulMocks();

            threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection);

            verify(authenticationService, times(1)).getCurrentUserId();
            verify(authenticationService, never()).getCurrentUser();
        }

        @Test
        @DisplayName("When getting threads by event id should throw EventNotFoundException if event with given id does not exist")
        public void whenGettingThreadsByEventIdShouldThrowEventNotFoundExceptionIfEventWithGivenIdDoesNotExist() {
            when(authenticationService.getCurrentUserId()).thenReturn(firstUser.getId());
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(false);
            assertThatThrownBy(() -> threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection))
                    .isInstanceOf(EventNotFoundException.class);

            verify(threadRepository, never()).findByEventId(any(UUID.class), any(Pageable.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When getting threads by event id should throw NotEventAttendeeException if performing user is not attending")
        public void whenGettingThreadsByEventIdShouldThrowNotEventAttendeeExceptionIfPerformingUserIsNotAttending() {
            when(authenticationService.getCurrentUserId()).thenReturn(secondUser.getId());
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(false);
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);

            assertThatThrownBy(() -> threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection))
                    .isInstanceOf(NotEventAttendeeException.class);
            verify(threadRepository, never()).findByEventId(any(UUID.class), any(Pageable.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When getting threads by event id should load threads with correct event id")
        public void whenGettingThreadsByEventIdShouldLoadThreadsWithCorrectEventId() {
            setupSuccessfulMocks();
            ArgumentCaptor<UUID> uuidArgumentCaptor = ArgumentCaptor.forClass(UUID.class);

            threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection);
            verify(threadRepository, times(1)).findByEventId(uuidArgumentCaptor.capture(), any(Pageable.class));

            UUID capturedEventId = uuidArgumentCaptor.getValue();

            assertThat(capturedEventId).isEqualTo(EventConstants.FIRST_EVENT_ID);
        }

        @Test
        @DisplayName("When getting threads by event id should correctly map page request for descending direction")
        public void whenGettingThreadsByEventIdShouldCorrectlyMapPageRequestForDescendingDirection() {
            setupSuccessfulMocks();
            ArgumentCaptor<PageRequest> pageRequestArgumentCaptor = ArgumentCaptor.forClass(PageRequest.class);

            threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection);

            verify(threadRepository, times(1)).findByEventId(any(UUID.class), pageRequestArgumentCaptor.capture());

            PageRequest capturedPageRequest = pageRequestArgumentCaptor.getValue();

            assertThat(capturedPageRequest).as("Expected capturedPageRequest before field assertions").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(capturedPageRequest.getPageNumber()).isEqualTo(pageNumber);
                softly.assertThat(capturedPageRequest.getPageSize()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE);
                softly.assertThat(capturedPageRequest.getSort()).isEqualTo(Sort.by(threadSortField.getSortField()).descending().and(Sort.by("id").descending()));
            });
        }

        @Test
        @DisplayName("When getting threads by event id should correctly map page request for ascending direction")
        public void whenGettingThreadsByEventIdShouldCorrectlyMapPageRequestForAscendingDirection() {
            setupSuccessfulMocks();
            final String idSortParam = "id";
            sortDirection = SortDirection.ASC;
            ArgumentCaptor<PageRequest> pageRequestArgumentCaptor = ArgumentCaptor.forClass(PageRequest.class);

            threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection);

            verify(threadRepository, times(1)).findByEventId(any(UUID.class), pageRequestArgumentCaptor.capture());

            PageRequest capturedPageRequest = pageRequestArgumentCaptor.getValue();

            assertThat(capturedPageRequest).as("Expected capturedPageRequest before field assertions").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(capturedPageRequest.getPageNumber()).isEqualTo(pageNumber);
                softly.assertThat(capturedPageRequest.getPageSize()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE);
                softly.assertThat(capturedPageRequest.getSort()).isEqualTo(Sort.by(threadSortField.getSortField()).ascending().and(Sort.by(idSortParam).ascending()));
            });
        }

        @Test
        @DisplayName("When getting threads by event id should correctly map page data to dto")
        public void whenGettingThreadsByEventIdShouldCorrectlyMapPageDataToDto() {
            setupSuccessfulMocks();

            ThreadOverviewPageDto returnedDtoPage = threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection);

            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(returnedDtoPage.pageNumber()).isEqualTo(pageZero.getNumber());
                softly.assertThat(returnedDtoPage.threads().size()).isEqualTo(pageZero.getContent().size());
                softly.assertThat(returnedDtoPage.totalElements()).isEqualTo(pageZero.getTotalElements());
                softly.assertThat(returnedDtoPage.totalPages()).isEqualTo(pageZero.getTotalPages());
                softly.assertThat(returnedDtoPage.lastPage()).isEqualTo(pageZero.isLast());
                softly.assertThat(returnedDtoPage.pageSize()).isEqualTo(pageZero.getSize());
            });
        }

        @Test
        @DisplayName("When getting threads by event id should return empty page if requested page is empty")
        public void whenGettingThreadsByEventIdShouldReturnEmptyPageIfRequestedPageIsEmpty() {
            when(paginationProperties.getDefaultPageSize()).thenReturn(PaginationConstants.DEFAULT_PAGE_SIZE);
            pageNumber = 1;

            when(authenticationService.getCurrentUserId()).thenReturn(secondUser.getId());
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByEventId(any(UUID.class), any(Pageable.class))).thenReturn(pageOne);

            ThreadOverviewPageDto returnedDtoPage = threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection);

            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(returnedDtoPage.pageNumber()).isEqualTo(pageOne.getNumber());
                softly.assertThat(returnedDtoPage.threads().size()).isEqualTo(pageOne.getContent().size());
                softly.assertThat(returnedDtoPage.totalElements()).isEqualTo(pageOne.getTotalElements());
                softly.assertThat(returnedDtoPage.totalPages()).isEqualTo(pageOne.getTotalPages());
                softly.assertThat(returnedDtoPage.lastPage()).isEqualTo(pageOne.isLast());
                softly.assertThat(returnedDtoPage.pageSize()).isEqualTo(pageOne.getSize());
            });
        }

        @Test
        @DisplayName("When getting threads by event id should correctly map thread to thread overview dto")
        public void whenGettingThreadsByEventIdShouldCorrectlyMapThreadToThreadOverviewDto() {
            when(paginationProperties.getDefaultPageSize()).thenReturn(PaginationConstants.DEFAULT_PAGE_SIZE);
            int pageElementCount = 1;
            when(authenticationService.getCurrentUserId()).thenReturn(secondUser.getId());
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            Thread thread = ThreadTestBuilder.firstThread().event(event).owner(firstUser).build();
            PageRequest pageRequest = preparePageRequest(pageNumber, threadSortField);
            pageZero = new PageImpl<>(
                    List.of(thread),
                    pageRequest,
                    pageElementCount
            );
            when(threadRepository.findByEventId(EventConstants.FIRST_EVENT_ID, pageRequest)).thenReturn(pageZero);

            ThreadOverviewPageDto returnedDtoPage = threadService.getThreadsByEventId(EventConstants.FIRST_EVENT_ID, pageNumber, threadSortField, sortDirection);

            assertThat(returnedDtoPage).as("Expected returned page").isNotNull();
            assertThat(returnedDtoPage.threads()).as("Expected mapped results before selecting first item").isNotEmpty();
            ThreadOverviewDto mappedThread = returnedDtoPage.threads().getFirst();

            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(returnedDtoPage.threads().size()).isEqualTo(pageElementCount);
                softly.assertThat(mappedThread.id()).isEqualTo(thread.getId());
                softly.assertThat(mappedThread.name()).isEqualTo(thread.getName());
                softly.assertThat(mappedThread.createDate()).isEqualTo(thread.getCreateDate());
                softly.assertThat(mappedThread.lastActivity()).isEqualTo(thread.getLastActivity());
                softly.assertThat(mappedThread.owner().getId()).isEqualTo(thread.getOwner().getId());
                softly.assertThat(mappedThread.replyCount()).isEqualTo(thread.getReplyCount());
                softly.assertThat(mappedThread.eventId()).isEqualTo(event.getId());
            });
        }

    }

    @Nested
    @DisplayName("Get thread in event tests:")
    class GetThreadInEventTests {

        private void setupSuccessfulOwnerAccessMocks() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUserId()).thenReturn(UserConstants.FIRST_USER_ID);
            when(eventRepository.isUserAttendeeOrOwner(UserConstants.FIRST_USER_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(threadOptional);
        }

        private void setupSuccessfulAttendeeAccessMocks() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUserId()).thenReturn(UserConstants.SECOND_USER_ID);
            when(eventRepository.isUserAttendeeOrOwner(UserConstants.SECOND_USER_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(threadOptional);
        }

        @Test
        @DisplayName("When getting thread in event should throw EventNotFoundException if event with given id does not exist")
        public void whenGettingThreadInEventShouldThrowEventNotFoundExceptionIfEventWithGivenIdDoesNotExist() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(false);

            assertThatThrownBy(() -> threadService.getThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(EventNotFoundException.class);

            verify(authenticationService, never()).getCurrentUserId();
            verify(eventRepository, never()).isUserAttendeeOrOwner(any(UUID.class), any(UUID.class));
            verify(threadRepository, never()).findByIdAndEventId(any(UUID.class), any(UUID.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When getting thread in event should retrieve performing user id from authentication service")
        public void whenGettingThreadInEventShouldRetrievePerformingUserIdFromAuthenticationService() {
            setupSuccessfulOwnerAccessMocks();

            threadService.getThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(authenticationService, times(1)).getCurrentUserId();
        }

        @Test
        @DisplayName("When getting thread in event should check if user is event owner or attendee")
        public void whenGettingThreadInEventShouldCheckIfUserIsEventOwnerOrAttendee() {
            setupSuccessfulOwnerAccessMocks();

            threadService.getThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(eventRepository, times(1)).isUserAttendeeOrOwner(UserConstants.FIRST_USER_ID, EventConstants.FIRST_EVENT_ID);
        }

        @Test
        @DisplayName("When getting thread in event should throw NotEventAttendeeException if user is not attending event")
        public void whenGettingThreadInEventShouldThrowNotEventAttendeeExceptionIfUserIsNotAttendingEvent() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUserId()).thenReturn(UserConstants.SECOND_USER_ID);
            when(eventRepository.isUserAttendeeOrOwner(UserConstants.SECOND_USER_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(false);

            assertThatThrownBy(() -> threadService.getThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(NotEventAttendeeException.class);

            verify(threadRepository, never()).findByIdAndEventId(any(UUID.class), any(UUID.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When getting thread in event should load thread with correct ids")
        public void whenGettingThreadInEventShouldLoadThreadWithCorrectIds() {
            setupSuccessfulAttendeeAccessMocks();

            threadService.getThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(threadRepository, times(1)).findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID);
        }

        @Test
        @DisplayName("When getting thread in event should throw ThreadNotFoundInEventException if thread does not exist")
        public void whenGettingThreadInEventShouldThrowThreadNotFoundInEventExceptionIfThreadDoesNotExist() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUserId()).thenReturn(UserConstants.FIRST_USER_ID);
            when(eventRepository.isUserAttendeeOrOwner(UserConstants.FIRST_USER_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> threadService.getThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(ThreadNotFoundInEventException.class);
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When getting thread in event should throw ThreadNotFoundInEventException if thread belongs to different event")
        public void whenGettingThreadInEventShouldThrowThreadNotFoundInEventExceptionIfThreadBelongsToDifferentEvent() {
            when(eventRepository.existsById(EventConstants.SECOND_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUserId()).thenReturn(UserConstants.FIRST_USER_ID);
            when(eventRepository.isUserAttendeeOrOwner(UserConstants.FIRST_USER_ID, EventConstants.SECOND_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.SECOND_EVENT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> threadService.getThreadInEvent(EventConstants.SECOND_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(ThreadNotFoundInEventException.class);
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When getting thread in event should allow event attendee who is not thread owner to load thread")
        public void whenGettingThreadInEventShouldAllowEventAttendeeWhoIsNotThreadOwnerToLoadThread() {
            setupSuccessfulAttendeeAccessMocks();

            ThreadDto output = threadService.getThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            assertThat(output).as("Expected output before field assertions").isNotNull();
            assertThat(output.getOwner()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(output.getId()).isEqualTo(ThreadConstants.FIRST_THREAD_ID);
                softly.assertThat(output.getOwner().getId()).isEqualTo(UserConstants.FIRST_USER_ID);
            });
        }

        @Test
        @DisplayName("When getting thread in event should correctly map thread to dto and not save anything")
        public void whenGettingThreadInEventShouldCorrectlyMapThreadToDtoAndNotSaveAnything() {
            setupSuccessfulOwnerAccessMocks();

            ThreadDto output = threadService.getThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            assertThat(output).as("Expected output before field assertions").isNotNull();
            assertThat(output.getOwner()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(output.getId()).isEqualTo(thread.getId());
                softly.assertThat(output.getEventId()).isEqualTo(event.getId());
                softly.assertThat(output.getOwner().getId()).isEqualTo(thread.getOwner().getId());
                softly.assertThat(output.getName()).isEqualTo(thread.getName());
                softly.assertThat(output.getContent()).isEqualTo(thread.getContent());
                softly.assertThat(output.getReplyCount()).isEqualTo(thread.getReplyCount());
                softly.assertThat(output.getCreateDate()).isEqualTo(thread.getCreateDate());
                softly.assertThat(output.getLastUpdate()).isEqualTo(thread.getLastUpdate());
                softly.assertThat(output.getEditCounter()).isEqualTo(thread.getEditCount());
            });

            verify(threadRepository, never()).save(any(Thread.class));
            verify(eventRepository, never()).save(any(Event.class));
        }
    }

    @Nested
    @DisplayName("Delete thread tests:")
    class DeleteThreadTests {

        private void setupSuccessfulDeleteMocks(User currentUser) {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(currentUser);
            when(eventRepository.isUserAttendeeOrOwner(currentUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID))
                    .thenReturn(threadOptional);
        }

        @Test
        @DisplayName("When deleting thread should delete it when performing user is the thread owner")
        public void whenDeletingThreadShouldDeleteItWhenPerformingUserIsTheThreadOwner() {
            setupSuccessfulDeleteMocks(firstUser);

            threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(threadRepository, times(1)).delete(thread);
            verify(threadRepository, never()).save(any(Thread.class));
            verify(eventRepository, never()).save(any(Event.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should delete it when performing user is the event owner but not the thread owner")
        public void whenDeletingThreadShouldDeleteItWhenPerformingUserIsTheEventOwnerButNotTheThreadOwner() {
            Thread secondUserThread = ThreadTestBuilder.firstThread().owner(secondUser).event(event).build();
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(firstUser);
            when(eventRepository.isUserAttendeeOrOwner(firstUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID))
                    .thenReturn(Optional.of(secondUserThread));

            threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(threadRepository, times(1)).delete(secondUserThread);
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should delete it when performing user is the event owner and thread owner is null")
        public void whenDeletingThreadShouldDeleteItWhenPerformingUserIsEventOwnerAndThreadOwnerIsNull() {
            Thread orphanedThread = ThreadTestBuilder.firstThread().owner(null).event(event).build();
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(firstUser);
            when(eventRepository.isUserAttendeeOrOwner(firstUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID))
                    .thenReturn(Optional.of(orphanedThread));

            threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(threadRepository, times(1)).delete(orphanedThread);
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should delete it when performing user is the thread owner and event owner is null")
        public void whenDeletingThreadShouldDeleteItWhenPerformingUserIsThreadOwnerAndEventOwnerIsNull() {
            Event ownerlessEvent = EventTestBuilder.firstEvent().owner(null).city(cityWarsaw).build();
            Thread threadOnOwnerlessEvent = ThreadTestBuilder.firstThread().owner(secondUser).event(ownerlessEvent).build();
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID))
                    .thenReturn(Optional.of(threadOnOwnerlessEvent));

            threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(threadRepository, times(1)).delete(threadOnOwnerlessEvent);
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should throw NotThreadOwnerException when thread owner is null and performing user is a non-owner attendee")
        public void whenDeletingThreadShouldThrowNotThreadOwnerExceptionWhenThreadOwnerIsNullAndPerformingUserIsNonOwnerAttendee() {
            Thread orphanedThread = ThreadTestBuilder.firstThread().owner(null).event(event).build();
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID))
                    .thenReturn(Optional.of(orphanedThread));

            assertThatThrownBy(() -> threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(NotThreadOwnerException.class);

            verify(threadRepository, never()).delete(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should throw NotThreadOwnerException when both thread and event owners are null")
        public void whenDeletingThreadShouldThrowNotThreadOwnerExceptionWhenBothThreadAndEventOwnersAreNull() {
            Event ownerlessEvent = EventTestBuilder.firstEvent().owner(null).city(cityWarsaw).build();
            Thread orphanedThread = ThreadTestBuilder.firstThread().owner(null).event(ownerlessEvent).build();
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID))
                    .thenReturn(Optional.of(orphanedThread));

            assertThatThrownBy(() -> threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(NotThreadOwnerException.class);

            verify(threadRepository, never()).delete(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should throw EventNotFoundException if there is no event with given id")
        public void whenDeletingThreadShouldThrowEventNotFoundExceptionIfThereIsNoEventWithGivenId() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(false);

            assertThatThrownBy(() -> threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(EventNotFoundException.class);

            verify(threadRepository, never()).delete(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should throw NotEventAttendeeException if performing user does not attend event")
        public void whenDeletingThreadShouldThrowNotEventAttendeeExceptionIfPerformingUserDoesNotAttendEvent() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(false);

            assertThatThrownBy(() -> threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(NotEventAttendeeException.class);

            verify(threadRepository, never()).delete(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should throw ThreadNotFoundInEventException if there is no thread with given id in event")
        public void whenDeletingThreadShouldThrowThreadNotFoundInEventExceptionIfThereIsNoThreadWithGivenIdInEvent() {
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(firstUser);
            when(eventRepository.isUserAttendeeOrOwner(firstUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(ThreadNotFoundInEventException.class);

            verify(threadRepository, never()).delete(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should throw NotThreadOwnerException if performing user is neither thread nor event owner")
        public void whenDeletingThreadShouldThrowNotThreadOwnerExceptionIfPerformingUserIsNeitherThreadNorEventOwner() {
            Thread secondUserThread = ThreadTestBuilder.firstThread().owner(firstUser).event(event).build();
            when(eventRepository.existsById(EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.FIRST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.FIRST_EVENT_ID))
                    .thenReturn(Optional.of(secondUserThread));

            assertThatThrownBy(() -> threadService.deleteThreadInEvent(EventConstants.FIRST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(NotThreadOwnerException.class);

            verify(threadRepository, never()).delete(any(Thread.class));
            verifyNoInteractions(notificationCommandService);
        }

        @Test
        @DisplayName("When deleting thread should delete it even if the event has already happened")
        public void whenDeletingThreadShouldDeleteItEvenIfTheEventHasAlreadyHappened() {
            Event pastEvent = EventTestBuilder.pastEvent().owner(firstUser).city(cityWarsaw).build();
            Thread pastThread = ThreadTestBuilder.firstThread().owner(secondUser).event(pastEvent).build();

            when(eventRepository.existsById(EventConstants.PAST_EVENT_ID)).thenReturn(true);
            when(authenticationService.getCurrentUser()).thenReturn(secondUser);
            when(eventRepository.isUserAttendeeOrOwner(secondUser.getId(), EventConstants.PAST_EVENT_ID)).thenReturn(true);
            when(threadRepository.findByIdAndEventId(ThreadConstants.FIRST_THREAD_ID, EventConstants.PAST_EVENT_ID))
                    .thenReturn(Optional.of(pastThread));

            threadService.deleteThreadInEvent(EventConstants.PAST_EVENT_ID, ThreadConstants.FIRST_THREAD_ID);

            verify(threadRepository, times(1)).delete(pastThread);
            verifyNoInteractions(notificationCommandService);
        }
    }
}
