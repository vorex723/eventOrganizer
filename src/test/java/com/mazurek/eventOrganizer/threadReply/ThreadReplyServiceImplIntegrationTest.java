package com.mazurek.eventOrganizer.threadReply;

import com.mazurek.eventOrganizer.DeletionService;
import com.mazurek.eventOrganizer.city.City;
import com.mazurek.eventOrganizer.city.CityRepository;
import com.mazurek.eventOrganizer.event.Event;
import com.mazurek.eventOrganizer.event.EventRepository;
import com.mazurek.eventOrganizer.event.EventService;
import com.mazurek.eventOrganizer.exception.auth.UserNotAuthenticatedException;
import com.mazurek.eventOrganizer.exception.common.InvalidPageNumberException;
import com.mazurek.eventOrganizer.exception.event.EventNotFoundException;
import com.mazurek.eventOrganizer.exception.event.NotEventAttendeeException;
import com.mazurek.eventOrganizer.exception.thread.*;
import com.mazurek.eventOrganizer.exception.user.UserNotFoundException;
import com.mazurek.eventOrganizer.testData.AuthHelper;
import com.mazurek.eventOrganizer.testData.TestDataInitializer;
import com.mazurek.eventOrganizer.testData.TestPersistenceQueries;
import com.mazurek.eventOrganizer.testData.builders.CityTestBuilder;
import com.mazurek.eventOrganizer.testData.builders.EventTestBuilder;
import com.mazurek.eventOrganizer.testData.builders.ThreadReplyTestBuilder;
import com.mazurek.eventOrganizer.testData.builders.ThreadTestBuilder;
import com.mazurek.eventOrganizer.testData.builders.dto.ThreadReplyCreateDtoTestBuilder;
import com.mazurek.eventOrganizer.thread.*;
import com.mazurek.eventOrganizer.thread.Thread;
import com.mazurek.eventOrganizer.threadReply.dto.ThreadReplyCreateDto;
import com.mazurek.eventOrganizer.threadReply.dto.ThreadReplyDto;
import com.mazurek.eventOrganizer.threadReply.dto.ThreadReplyPageDto;
import com.mazurek.eventOrganizer.user.User;
import com.mazurek.eventOrganizer.user.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static com.mazurek.eventOrganizer.testData.TestConstants.*;
import static com.mazurek.eventOrganizer.testData.TestFailureHelper.requirePresent;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


@SpringBootTest
@ActiveProfiles("test")
@DisplayName("ThreadReplyService integration tests:")
public class ThreadReplyServiceImplIntegrationTest {

    @Autowired
    private EventService eventService;
    @Autowired
    private ThreadReplyService threadReplyService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ThreadRepository threadRepository;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private CityRepository cityRepository;
    @PersistenceContext
    private EntityManager entityManager;
    @Autowired
    private ThreadReplyRepository threadReplyRepository;
    @Autowired
    private DeletionService deletionService;
    @Autowired
    private TestPersistenceQueries persistenceQueries;
    @Autowired
    private AuthHelper authHelper;
    @Autowired
    private TestDataInitializer testDataInitializer;

    private UUID savedEventId;
    private UUID savedThreadId;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        deletionService.deleteAllSafe();
        authHelper.setupRolesAndUsers();
        savedEventId = testDataInitializer.setupFirstEvent();
        savedThreadId = testDataInitializer.setupThreadInEventByFirstUser(savedEventId);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        deletionService.deleteAllSafe();
    }

    @Nested
    @DisplayName("Create reply tests:")
    class CreateReplyTests {

        private ThreadReplyCreateDto threadReplyCreateDto;

        @BeforeEach
        void setUp() {
            threadReplyCreateDto = ThreadReplyCreateDtoTestBuilder.firstReply().build();
        }

        @Test
        @DisplayName("When creating thread reply in event thread should throw EventNotFoundException if event with given id does not exist")
        public void whenCreatingThreadReplyInEventThreadShouldThrowEventNotFoundExceptionIfEventWithGivenIdDoesNotExist() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.createReplyInThread(threadReplyCreateDto, EventConstants.NOT_EXISTING_EVENT_ID, savedThreadId))
                    .isInstanceOf(EventNotFoundException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When creating thread reply in event thread should throw NotEventAttendeeException if user is not attending event with given id")
        public void whenCreatingThreadReplyInEventThreadShouldThrowNotEventAttendeeExceptionIfUserIsNotAttendingEventWithGivenId() {
            authHelper.setupSecurityContextForSecondUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.createReplyInThread(threadReplyCreateDto, savedEventId, savedThreadId))
                    .isInstanceOf(NotEventAttendeeException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When creating thread reply in event thread should throw ThreadNotFoundInEventException if thread with given id does not exist")
        public void whenCreatingThreadReplyInEventThreadShouldThrowThreadNotFoundInEventExceptionIfThreadWithGivenIdDoesNotExist() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.createReplyInThread(threadReplyCreateDto, savedEventId, ThreadConstants.FIRST_THREAD_ID))
                    .isInstanceOf(ThreadNotFoundInEventException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When creating thread reply in event thread should throw ThreadNotFoundInEventException if thread with given id exists but is not related to event with given id")
        public void whenCreatingThreadReplyInEventThreadShouldThrowThreadNotFoundInEventExceptionIfThreadWithGivenIdExistsButIsNotRelatedToEventWithGivenId() {
            UUID secondSavedEventId = testDataInitializer.setupEventByFirstUser();
            UUID secondSavedThreadId = testDataInitializer.setupThreadInEventByFirstUser(secondSavedEventId);

            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.createReplyInThread(threadReplyCreateDto, savedEventId, secondSavedThreadId))
                    .as("Thread with given id and event with given id are not related, should not allow for creating thread reply")
                    .isInstanceOf(ThreadNotFoundInEventException.class);

            assertThatThrownBy(() -> threadReplyService.createReplyInThread(threadReplyCreateDto, secondSavedEventId, savedThreadId))
                    .as("Thread with given id and event with given id are not related, should not allow for creating thread reply")
                    .isInstanceOf(ThreadNotFoundInEventException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When creating thread reply in event thread should allow event attendee who does not own the thread to create reply")
        public void whenCreatingThreadReplyInEventThreadShouldAllowEventAttendeeWhoDoesNotOwnTheThreadToCreateReply() {
            testDataInitializer.addSecondUserToAttendees(savedEventId);
            authHelper.setupSecurityContextForSecondUser();

            UUID savedThreadReplyId = threadReplyService.createReplyInThread(threadReplyCreateDto, savedEventId, savedThreadId).getId();

            ThreadReply savedThreadReply = requirePresent(
                    threadReplyRepository.findById(savedThreadReplyId),
                    "Expected attendee's created reply to exist before persistence assertions");

            assertThat(savedThreadReply.getThread()).as("Expected mapped relationship before dereference").isNotNull();
            assertThat(savedThreadReply.getReplier()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(savedThreadReply.getThread().getId()).isEqualTo(savedThreadId);
                softly.assertThat(savedThreadReply.getReplier().getEmail()).isEqualTo(UserConstants.SECOND_USER_EMAIL);
                softly.assertThat(savedThreadReply.getContent()).isEqualTo(threadReplyCreateDto.getReplyContent());
            });
        }

        @Test
        @DisplayName("When creating thread reply in event thread should save it with correct data and relationships in database")
        public void whenCreatingThreadReplyInEventThreadShouldSaveItWithCorrectDataAndRelationshipsInDatabase() {
            authHelper.setupSecurityContextForFirstUser();

            UUID savedThreadReplyId = threadReplyService.createReplyInThread(threadReplyCreateDto, savedEventId, savedThreadId).getId();

            ThreadReply savedThreadReply = requirePresent(
                    threadReplyRepository.findById(savedThreadReplyId),
                    "Expected created reply to exist before relationship assertions");
            User threadReplyOwner = userRepository.findByEmail(UserConstants.FIRST_USER_EMAIL).orElseThrow(UserNotFoundException::new);
            Thread thread = requirePresent(
                    threadRepository.findById(savedThreadId),
                    "Expected parent thread to exist before reply relationship assertions");

            assertThat(savedThreadReply.getThread()).as("Expected mapped relationship before dereference").isNotNull();
            assertThat(savedThreadReply.getReplier()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(savedThreadReply.getReplyDate()).isEqualTo(TimeConstants.NOW);
                softly.assertThat(savedThreadReply.getLastUpdate()).isEqualTo(TimeConstants.NOW);
                softly.assertThat(savedThreadReply.getEditCount()).isZero();
                softly.assertThat(savedThreadReply.getContent())
                        .as("Content of the thread reply must match the dto")
                        .isEqualTo(threadReplyCreateDto.getReplyContent());
                softly.assertThat(savedThreadReply.getThread())
                        .as("Thread in thread reply must be set to the one with given id")
                        .isEqualTo(thread);
                softly.assertThat(savedThreadReply.getReplier())
                        .as("Creator of thread reply must be set to the user making the request")
                        .isEqualTo(threadReplyOwner);
                softly.assertThat(savedThreadReply.getReplyDate())
                        .as("Thread reply creation date must equal lastUpdate on creation")
                        .isEqualTo(savedThreadReply.getLastUpdate());
            });
        }

        @Test
        @DisplayName("When creating reply with maximum content should persist it")
        void whenCreatingReplyWithMaximumContentShouldPersistIt() {
            String maximumContent = "a".repeat(1000);
            threadReplyCreateDto.setReplyContent(maximumContent);
            authHelper.setupSecurityContextForFirstUser();

            UUID replyId = threadReplyService.createReplyInThread(
                    threadReplyCreateDto,
                    savedEventId,
                    savedThreadId
            ).getId();

            ThreadReply savedReply = requirePresent(
                    threadReplyRepository.findById(replyId),
                    "Expected created reply to exist before maximum content assertions");
            assertThat(savedReply.getContent())
                    .isEqualTo(maximumContent);
        }
        @Test
        @DisplayName("When creating thread reply in event thread should update thread fields")
        public void whenCreatingThreadReplyInEventThreadShouldUpdateThreadFields() {
            authHelper.setupSecurityContextForFirstUser();

            Thread threadBefore = requirePresent(
                    threadRepository.findById(savedThreadId),
                    "Expected parent thread to exist before creating reply");
            threadBefore.setLastActivity(TimeConstants.ONE_HOUR_AGO);
            int replyCountBefore = threadBefore.getReplyCount();
            threadRepository.saveAndFlush(threadBefore);

            threadReplyService.createReplyInThread(threadReplyCreateDto, savedEventId, savedThreadId);

            Thread threadAfter = requirePresent(
                    threadRepository.findById(savedThreadId),
                    "Expected parent thread to exist after creating reply");

            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(threadAfter.getReplyCount()).isGreaterThan(replyCountBefore);
                softly.assertThat(threadAfter.getReplyCount()).isEqualTo(replyCountBefore+1);
                softly.assertThat(threadAfter.getLastActivity()).isEqualTo(TimeConstants.NOW);

            });

        }

    }

    @Nested
    @DisplayName("Update reply tests:")
    class UpdateReplyTests {

        private UUID savedThreadReplyId;

        private ThreadReplyCreateDto threadReplyUpdateDto;

        @BeforeEach
        void setUp() {
            savedThreadReplyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, savedThreadId);

            threadReplyUpdateDto = ThreadReplyCreateDtoTestBuilder.firstReplyUpdate()
                    .replyContent(ThreadReplyConstants.THIRD_REPLY_CONTENT)
                    .build();
        }

        @Test
        @DisplayName("When updating thread reply should throw EventNotFoundException if event with given id does not exist")
        public void whenUpdatingThreadReplyShouldThrowEventNotFoundExceptionIfEventWithGivenIdDoesNotExist() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, EventConstants.NOT_EXISTING_EVENT_ID, savedThreadId, savedThreadReplyId))
                    .isInstanceOf(EventNotFoundException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When updating thread reply should throw NotEventAttendeeException if user is not attending event anymore")
        public void whenUpdatingThreadReplyShouldThrowNotEventAttendeeExceptionIfUserIsNotAttendingEventAnymore() {
            authHelper.setupSecurityContextForSecondUser();
            eventService.addAttendeeToEvent(savedEventId);
            UUID secondThreadReplyId = testDataInitializer.setupThreadReplyInThreadBySecondUser(savedEventId, savedThreadId);
            authHelper.setupSecurityContextForSecondUser();
            eventService.removeAttendeeFromEvent(savedEventId);

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, savedEventId, savedThreadId, secondThreadReplyId))
                    .as("If user is not attending event anymore should throw NotEventAttendeeException")
                    .isInstanceOf(NotEventAttendeeException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When updating thread reply should throw ThreadNotFoundInEventException if thread with given id does not exist")
        public void whenUpdatingThreadReplyShouldThrowThreadNotFoundInEventExceptionIfThreadWithGivenIdDoesNotExist() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, savedEventId, ThreadConstants.NOT_EXISTING_THREAD_ID, savedThreadReplyId))
                    .isInstanceOf(ThreadNotFoundInEventException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When updating thread reply should throw ThreadNotFoundInEventException if thread with given id is not related with event with given id")
        public void whenUpdatingThreadReplyShouldThrowThreadNotFoundInEventExceptionIfThreadWithGivenIdIsNotRelatedWithEventWithGivenId() {
            UUID secondSavedEventId = testDataInitializer.setupEventByFirstUser();
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, secondSavedEventId, savedThreadId, savedThreadReplyId))
                    .as("When updating event thread reply should throw ThreadNotFoundInEventException if event and thread are not related.")
                    .isInstanceOf(ThreadNotFoundInEventException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When updating thread reply should throw ReplyNotFoundInThreadException if reply with given id does not exist")
        public void whenUpdatingThreadReplyShouldThrowReplyNotFoundInThreadException() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, savedEventId, savedThreadId, ThreadReplyConstants.NOT_EXISTING_REPLY_ID))
                    .isInstanceOf(ReplyNotFoundInThreadException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When updating thread reply should throw ReplyNotFoundInThreadException if thread reply with given id is not related with thread with given id")
        public void whenUpdatingThreadReplyShouldThrowReplyNotFoundInThreadExceptionIfThreadReplyIsNotRelatedWithThread() {
            UUID secondSavedThreadId = testDataInitializer.setupThreadInEventByFirstUser(savedEventId);
            UUID secondThreadReplyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, secondSavedThreadId);

            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, savedEventId, secondSavedThreadId, savedThreadReplyId))
                    .as("Thread and thread reply are not related, should not allow to update thread reply")
                    .isInstanceOf(ReplyNotFoundInThreadException.class);

            assertThatThrownBy(() -> threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, savedEventId, savedThreadId, secondThreadReplyId))
                    .as("Thread and thread reply are not related, should not allow to update thread reply")
                    .isInstanceOf(ReplyNotFoundInThreadException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When updating thread reply should throw NotThreadReplyOwnerException if user tries to modify a reply they do not own")
        public void whenUpdatingThreadReplyShouldThrowNotThreadReplyOwnerExceptionIfUserTriesToModifyNotHisReply() {
            authHelper.setupSecurityContextForSecondUser();
            eventService.addAttendeeToEvent(savedEventId);

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, savedEventId, savedThreadId, savedThreadReplyId))
                    .as("Expected NotThreadReplyOwnerException when non-owner tries to modify thread reply.")
                    .isInstanceOf(NotThreadReplyOwnerException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When updating thread reply should persist all updated fields in the database")
        public void whenUpdatingThreadReplyShouldPersistAllUpdatedFieldsInDatabase() {
            authHelper.setupSecurityContextForFirstUser();

            ThreadReply beforeUpdate = requirePresent(
                    threadReplyRepository.findById(savedThreadReplyId),
                    "Expected reply to exist before update");
            int oldEditCounter = beforeUpdate.getEditCount();
            Instant oldReplyDate = beforeUpdate.getReplyDate();
            UUID oldThreadId = beforeUpdate.getThread().getId();
            UUID oldReplierId = beforeUpdate.getReplier().getId();

            var beforeSideEffects = persistenceQueries.threadState();

            threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, savedEventId, savedThreadId, savedThreadReplyId);

            ThreadReply updatedThreadReply = requirePresent(
                    threadReplyRepository.findById(savedThreadReplyId),
                    "Expected updated reply to exist before persistence assertions");

            assertThat(updatedThreadReply.getThread()).as("Expected mapped relationship before dereference").isNotNull();
            assertThat(updatedThreadReply.getReplier()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(updatedThreadReply.getContent())
                        .as("Content must be updated to the value from update dto")
                        .isEqualTo(threadReplyUpdateDto.getReplyContent());
                softly.assertThat(updatedThreadReply.getEditCount())
                        .as("Edit counter must be incremented by exactly 1")
                        .isEqualTo(oldEditCounter + 1);
                softly.assertThat(updatedThreadReply.getReplyDate())
                        .as("Reply creation date must stay unchanged on update")
                        .isEqualTo(oldReplyDate);
                softly.assertThat(updatedThreadReply.getThread().getId())
                        .as("Reply must remain related to the same thread after update")
                        .isEqualTo(oldThreadId);
                softly.assertThat(updatedThreadReply.getReplier().getId())
                        .as("Reply owner must remain unchanged on update")
                        .isEqualTo(oldReplierId);
                softly.assertThat(updatedThreadReply.getLastUpdate())
                        .as("LastUpdate must use the application clock")
                        .isEqualTo(TimeConstants.NOW);
            });
            var afterSideEffects = persistenceQueries.threadState();
            for (String table : List.of("threads", "events", "attendees", "notifications", "deliveries")) {
                assertThat(afterSideEffects.get(table)).as("Editing must preserve unrelated rows in %s", table)
                        .isEqualTo(beforeSideEffects.get(table));
            }
        }

        @Test
        @DisplayName("When updating reply with maximum content should persist it")
        void whenUpdatingReplyWithMaximumContentShouldPersistIt() {
            String maximumContent = "a".repeat(1000);
            threadReplyUpdateDto.setReplyContent(maximumContent);
            authHelper.setupSecurityContextForFirstUser();

            threadReplyService.updateThreadReplyInEventThread(
                    threadReplyUpdateDto,
                    savedEventId,
                    savedThreadId,
                    savedThreadReplyId
            );

            ThreadReply updatedReply = requirePresent(
                    threadReplyRepository.findById(savedThreadReplyId),
                    "Expected updated reply to exist before maximum content assertions");
            assertThat(updatedReply.getContent()).isEqualTo(maximumContent);
        }

        @Test
        @DisplayName("When updating thread reply should not change parent thread last activity and reply count")
        public void whenUpdatingThreadReplyShouldNotChangeParentThreadLastActivityAndReplyCount() {
            authHelper.setupSecurityContextForFirstUser();

            Thread threadBeforeUpdate = requirePresent(
                    threadRepository.findById(savedThreadId),
                    "Expected parent thread to exist before updating reply");
            threadBeforeUpdate.setLastActivity(TimeConstants.TWO_HOURS_AGO);
            threadRepository.saveAndFlush(threadBeforeUpdate);
            Instant lastActivityBeforeUpdate = threadBeforeUpdate.getLastActivity();
            int replyCountBeforeUpdate = threadBeforeUpdate.getReplyCount();

            threadReplyService.updateThreadReplyInEventThread(threadReplyUpdateDto, savedEventId, savedThreadId, savedThreadReplyId);

            Thread threadAfterUpdate = requirePresent(
                    threadRepository.findById(savedThreadId),
                    "Expected parent thread to exist after updating reply");

            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(threadAfterUpdate.getLastActivity())
                        .as("Updating a reply should not affect the parent thread last activity")
                        .isEqualTo(lastActivityBeforeUpdate);
                softly.assertThat(threadAfterUpdate.getReplyCount())
                        .as("Updating a reply should not affect the parent thread reply count")
                        .isEqualTo(replyCountBeforeUpdate);
            });
        }
    }


    @Nested
    @DisplayName("Get thread replies in event thread tests:")
    class GetThreadRepliesInEventThreadTests {

        private int pageNumber;

        @BeforeEach
        void setUp() {
            pageNumber = PaginationConstants.PAGE_ZERO;
            testDataInitializer.addSecondUserToAttendees(savedEventId);
        }

        private ThreadReply getStoredReply(UUID replyId) {
            return requirePresent(
                    threadReplyRepository.findById(replyId),
                    "Expected stored reply to exist before lookup or date setup: " + replyId);
        }

        private void setReplyDate(UUID replyId, Instant replyDate) {
            ThreadReply threadReply = getStoredReply(replyId);
            threadReply.setReplyDate(replyDate);
            threadReplyRepository.saveAndFlush(threadReply);
        }

        private void setLastUpdate(UUID replyId, Instant lastUpdate) {
            ThreadReply threadReply = getStoredReply(replyId);
            threadReply.setLastUpdate(lastUpdate);
            threadReplyRepository.saveAndFlush(threadReply);
        }

        private List<UUID> getReplyIds(ThreadReplyPageDto threadReplyPageDto) {
            return threadReplyPageDto.replies().stream()
                    .map(ThreadReplyDto::getId)
                    .toList();
        }

        @Test
        @DisplayName("When getting thread replies in event thread should throw UserNotAuthenticatedException if user is not authenticated")
        public void whenGettingThreadRepliesInEventThreadShouldThrowUserNotAuthenticatedExceptionIfUserIsNotAuthenticated() {
            SecurityContextHolder.clearContext();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.getRepliesInEventThread(
                    savedEventId,
                    savedThreadId,
                    pageNumber
            )).isInstanceOf(UserNotAuthenticatedException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should throw InvalidPageNumberException if page number is below zero")
        public void whenGettingThreadRepliesInEventThreadShouldThrowInvalidPageNumberExceptionIfPageNumberIsBelowZero() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.getRepliesInEventThread(
                    savedEventId,
                    savedThreadId,
                    PaginationConstants.PAGE_MINUS_ONE
            )).isInstanceOf(InvalidPageNumberException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should throw EventNotFoundException if event with given id does not exist")
        public void whenGettingThreadRepliesInEventThreadShouldThrowEventNotFoundExceptionIfEventWithGivenIdDoesNotExist() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.getRepliesInEventThread(
                    EventConstants.NOT_EXISTING_EVENT_ID,
                    savedThreadId,
                    pageNumber
            )).isInstanceOf(EventNotFoundException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should throw NotEventAttendeeException if user is not attending event")
        public void whenGettingThreadRepliesInEventThreadShouldThrowNotEventAttendeeExceptionIfUserIsNotAttendingEvent() {
            UUID secondEventId = testDataInitializer.setupEventByFirstUser();
            UUID secondThreadId = testDataInitializer.setupThreadInEventByFirstUser(secondEventId);
            authHelper.setupSecurityContextForSecondUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.getRepliesInEventThread(
                    secondEventId,
                    secondThreadId,
                    pageNumber
            )).isInstanceOf(NotEventAttendeeException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should throw ThreadNotFoundInEventException if thread with given id does not exist")
        public void whenGettingThreadRepliesInEventThreadShouldThrowThreadNotFoundInEventExceptionIfThreadWithGivenIdDoesNotExist() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.getRepliesInEventThread(
                    savedEventId,
                    ThreadConstants.NOT_EXISTING_THREAD_ID,
                    pageNumber
            )).isInstanceOf(ThreadNotFoundInEventException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should throw ThreadNotFoundInEventException if thread belongs to different event")
        public void whenGettingThreadRepliesInEventThreadShouldThrowThreadNotFoundInEventExceptionIfThreadBelongsToDifferentEvent() {
            UUID secondEventId = testDataInitializer.setupEventByFirstUser();
            UUID secondThreadId = testDataInitializer.setupThreadInEventByFirstUser(secondEventId);
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.getRepliesInEventThread(
                    savedEventId,
                    secondThreadId,
                    pageNumber
            )).isInstanceOf(ThreadNotFoundInEventException.class);

            assertThatThrownBy(() -> threadReplyService.getRepliesInEventThread(
                    secondEventId,
                    savedThreadId,
                    pageNumber
            )).isInstanceOf(ThreadNotFoundInEventException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected service operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should return empty first page if thread has no replies")
        public void whenGettingThreadRepliesInEventThreadShouldReturnEmptyFirstPageIfThreadHasNoReplies() {
            authHelper.setupSecurityContextForSecondUser();

            var beforeRead = persistenceQueries.threadState();

            ThreadReplyPageDto output = threadReplyService.getRepliesInEventThread(savedEventId, savedThreadId, pageNumber);

            assertThat(output).as("Expected output before field assertions").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(output.replies()).isEmpty();
                softly.assertThat(output.pageNumber()).isEqualTo(PaginationConstants.PAGE_ZERO);
                softly.assertThat(output.pageSize()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE);
                softly.assertThat(output.totalElements()).isZero();
                softly.assertThat(output.totalPages()).isZero();
                softly.assertThat(output.lastPage()).isTrue();
            });
            assertThat(persistenceQueries.threadState())
                    .as("Reading threads or replies must not mutate committed rows or outbox")
                    .isEqualTo(beforeRead);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should return reply dtos with correct data for event attendee")
        public void whenGettingThreadRepliesInEventThreadShouldReturnReplyDtosWithCorrectDataForEventAttendee() {
            UUID olderReplyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(
                    savedEventId,
                    savedThreadId,
                    ThreadReplyConstants.FIRST_REPLY_CONTENT
            );
            UUID newerReplyId = testDataInitializer.setupThreadReplyInThreadBySecondUser(
                    savedEventId,
                    savedThreadId,
                    ThreadReplyConstants.SECOND_REPLY_CONTENT
            );

            setReplyDate(olderReplyId, TimeConstants.TWO_HOURS_AGO);
            setReplyDate(newerReplyId, TimeConstants.ONE_HOUR_AGO);
            setLastUpdate(olderReplyId, TimeConstants.TWO_HOURS_AGO);
            setLastUpdate(newerReplyId, TimeConstants.NOW);

            ThreadReply expectedOldestReply = getStoredReply(olderReplyId);
            authHelper.setupSecurityContextForSecondUser();

            var beforeRead = persistenceQueries.threadState();

            ThreadReplyPageDto output = threadReplyService.getRepliesInEventThread(savedEventId, savedThreadId, pageNumber);
            assertThat(output).as("Expected returned page").isNotNull();
            assertThat(output.replies()).as("Expected mapped results before selecting first item").isNotEmpty();
            ThreadReplyDto firstReplyDto = output.replies().getFirst();

            assertThat(output).as("Expected output before field assertions").isNotNull();
            assertThat(firstReplyDto).as("Expected firstReplyDto before field assertions").isNotNull();
            assertThat(firstReplyDto.getReplier()).as("Expected mapped relationship before dereference").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(getReplyIds(output)).containsExactly(olderReplyId, newerReplyId);
                softly.assertThat(output.pageNumber()).isEqualTo(PaginationConstants.PAGE_ZERO);
                softly.assertThat(output.pageSize()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE);
                softly.assertThat(output.totalElements()).isEqualTo(2);
                softly.assertThat(output.totalPages()).isEqualTo(1);
                softly.assertThat(output.lastPage()).isTrue();
                softly.assertThat(firstReplyDto.getId()).isEqualTo(expectedOldestReply.getId());
                softly.assertThat(firstReplyDto.getThreadId()).isEqualTo(savedThreadId);
                softly.assertThat(firstReplyDto.getContent()).isEqualTo(expectedOldestReply.getContent());
                softly.assertThat(firstReplyDto.getReplyDate()).isEqualTo(expectedOldestReply.getReplyDate());
                softly.assertThat(firstReplyDto.getLastUpdate()).isEqualTo(expectedOldestReply.getLastUpdate());
                softly.assertThat(firstReplyDto.getEditCounter()).isEqualTo(expectedOldestReply.getEditCount());
                softly.assertThat(firstReplyDto.getReplier().getId()).isEqualTo(expectedOldestReply.getReplier().getId());
            });
            assertThat(persistenceQueries.threadState())
                    .as("Reading threads or replies must not mutate committed rows or outbox")
                    .isEqualTo(beforeRead);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should return replies from correct thread only")
        public void whenGettingThreadRepliesInEventThreadShouldReturnRepliesFromCorrectThreadOnly() {
            UUID targetOlderReplyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(
                    savedEventId,
                    savedThreadId,
                    ThreadReplyConstants.FIRST_REPLY_CONTENT
            );
            UUID targetNewerReplyId = testDataInitializer.setupThreadReplyInThreadBySecondUser(
                    savedEventId,
                    savedThreadId,
                    ThreadReplyConstants.SECOND_REPLY_CONTENT
            );
            UUID secondThreadId = testDataInitializer.setupThreadInEventByFirstUser(savedEventId);
            UUID secondEventId = testDataInitializer.setupEventByFirstUser();
            UUID threadFromSecondEventId = testDataInitializer.setupThreadInEventByFirstUser(secondEventId);

            testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, secondThreadId, ThreadReplyConstants.THIRD_REPLY_CONTENT);
            testDataInitializer.setupThreadReplyInThreadByFirstUser(secondEventId, threadFromSecondEventId, ThreadReplyConstants.OLD_REPLY_CONTENT);

            setReplyDate(targetOlderReplyId, TimeConstants.TWO_HOURS_AGO);
            setReplyDate(targetNewerReplyId, TimeConstants.ONE_HOUR_AGO);

            authHelper.setupSecurityContextForSecondUser();

            var beforeRead = persistenceQueries.threadState();

            ThreadReplyPageDto output = threadReplyService.getRepliesInEventThread(savedEventId, savedThreadId, pageNumber);

            assertThat(output).as("Expected output before field assertions").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(getReplyIds(output)).containsExactly(targetOlderReplyId, targetNewerReplyId);
                softly.assertThat(output.replies()).allSatisfy(reply -> softly.assertThat(reply.getThreadId()).isEqualTo(savedThreadId));
            });
            assertThat(persistenceQueries.threadState())
                    .as("Reading threads or replies must not mutate committed rows or outbox")
                    .isEqualTo(beforeRead);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should return replies sorted by reply date ascending")
        public void whenGettingThreadRepliesInEventThreadShouldReturnRepliesSortedByReplyDateAscending() {
            UUID newestReplyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(
                    savedEventId,
                    savedThreadId,
                    ThreadReplyConstants.FIRST_REPLY_CONTENT
            );
            UUID middleReplyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(
                    savedEventId,
                    savedThreadId,
                    ThreadReplyConstants.SECOND_REPLY_CONTENT
            );
            UUID oldestReplyId = testDataInitializer.setupThreadReplyInThreadBySecondUser(
                    savedEventId,
                    savedThreadId,
                    ThreadReplyConstants.THIRD_REPLY_CONTENT
            );

            setReplyDate(newestReplyId, TimeConstants.NOW);
            setReplyDate(middleReplyId, TimeConstants.ONE_HOUR_AGO);
            setReplyDate(oldestReplyId, TimeConstants.TWO_HOURS_AGO);

            authHelper.setupSecurityContextForSecondUser();

            var beforeRead = persistenceQueries.threadState();

            ThreadReplyPageDto output = threadReplyService.getRepliesInEventThread(savedEventId, savedThreadId, pageNumber);

            assertThat(getReplyIds(output))
                    .containsExactly(oldestReplyId, middleReplyId, newestReplyId);
            assertThat(persistenceQueries.threadState())
                    .as("Reading threads or replies must not mutate committed rows or outbox")
                    .isEqualTo(beforeRead);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should use id as stable secondary sort when reply dates are equal")
        public void whenGettingThreadRepliesInEventThreadShouldUseIdAsStableSecondarySortWhenReplyDatesAreEqual() {
            List<UUID> savedReplyIds = testDataInitializer.setupThreadRepliesInThreadByFirstUser(
                    savedEventId,
                    savedThreadId,
                    PaginationConstants.FIVE_ELEMENTS
            );
            Instant sameReplyDate = TimeConstants.ONE_HOUR_AGO;
            savedReplyIds.forEach(replyId -> setReplyDate(replyId, sameReplyDate));

            authHelper.setupSecurityContextForSecondUser();

            var beforeRead = persistenceQueries.threadState();

            ThreadReplyPageDto firstOutput = threadReplyService.getRepliesInEventThread(savedEventId, savedThreadId, pageNumber);
            ThreadReplyPageDto secondOutput = threadReplyService.getRepliesInEventThread(savedEventId, savedThreadId, pageNumber);

            List<UUID> expectedDatabaseOrder = savedReplyIds.stream()
                    .sorted(Comparator.comparing(UUID::toString).reversed())
                    .toList();

            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(getReplyIds(firstOutput)).containsExactlyElementsOf(expectedDatabaseOrder);
                softly.assertThat(getReplyIds(secondOutput)).containsExactlyElementsOf(getReplyIds(firstOutput));
            });
            assertThat(persistenceQueries.threadState())
                    .as("Reading threads or replies must not mutate committed rows or outbox")
                    .isEqualTo(beforeRead);
        }

        @Test
        @DisplayName("When getting thread replies in event thread should correctly paginate across multiple pages")
        public void whenGettingThreadRepliesInEventThreadShouldCorrectlyPaginateAcrossMultiplePages() {
            List<UUID> expectedIds = testDataInitializer.setupThreadRepliesInThreadByFirstUser(
                    savedEventId,
                    savedThreadId,
                    PaginationConstants.DEFAULT_PAGE_SIZE + 1
            );
            for (int index = 0; index < expectedIds.size(); index++) {
                setReplyDate(expectedIds.get(index), TimeConstants.TWO_HOURS_AGO.plusSeconds(index));
            }
            authHelper.setupSecurityContextForSecondUser();

            var beforeRead = persistenceQueries.threadState();

            ThreadReplyPageDto firstPage = threadReplyService.getRepliesInEventThread(
                    savedEventId,
                    savedThreadId,
                    PaginationConstants.PAGE_ZERO
            );
            ThreadReplyPageDto secondPage = threadReplyService.getRepliesInEventThread(
                    savedEventId,
                    savedThreadId,
                    PaginationConstants.PAGE_ONE
            );

            List<UUID> firstPageReplyIds = getReplyIds(firstPage);
            List<UUID> secondPageReplyIds = getReplyIds(secondPage);

            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(firstPage.replies()).hasSize(PaginationConstants.DEFAULT_PAGE_SIZE);
                softly.assertThat(firstPage.pageNumber()).isEqualTo(PaginationConstants.PAGE_ZERO);
                softly.assertThat(firstPage.pageSize()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE);
                softly.assertThat(firstPage.totalElements()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE + 1L);
                softly.assertThat(firstPage.totalPages()).isEqualTo(2);
                softly.assertThat(firstPage.lastPage()).isFalse();

                softly.assertThat(secondPage.replies()).hasSize(1);
                softly.assertThat(secondPage.pageNumber()).isEqualTo(PaginationConstants.PAGE_ONE);
                softly.assertThat(secondPage.pageSize()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE);
                softly.assertThat(secondPage.totalElements()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE + 1L);
                softly.assertThat(secondPage.totalPages()).isEqualTo(2);
                softly.assertThat(secondPage.lastPage()).isTrue();

                softly.assertThat(firstPageReplyIds).doesNotContainAnyElementsOf(secondPageReplyIds);
            });
            assertThat(persistenceQueries.threadState())
                    .as("Reading threads or replies must not mutate committed rows or outbox")
                    .isEqualTo(beforeRead);
            assertThat(firstPageReplyIds).containsExactlyElementsOf(expectedIds.subList(0, PaginationConstants.DEFAULT_PAGE_SIZE));
            assertThat(secondPageReplyIds).containsExactlyElementsOf(expectedIds.subList(PaginationConstants.DEFAULT_PAGE_SIZE, expectedIds.size()));
        }

        @Test
        @DisplayName("When getting thread replies in event thread should return empty page beyond last available page with preserved metadata")
        public void whenGettingThreadRepliesInEventThreadShouldReturnEmptyPageBeyondLastAvailablePageWithPreservedMetadata() {
            testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, savedThreadId, ThreadReplyConstants.FIRST_REPLY_CONTENT);
            testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, savedThreadId, ThreadReplyConstants.SECOND_REPLY_CONTENT);
            authHelper.setupSecurityContextForSecondUser();

            var beforeRead = persistenceQueries.threadState();

            ThreadReplyPageDto output = threadReplyService.getRepliesInEventThread(
                    savedEventId,
                    savedThreadId,
                    PaginationConstants.PAGE_ONE
            );

            assertThat(output).as("Expected output before field assertions").isNotNull();
            SoftAssertions.assertSoftly(softly -> {
                softly.assertThat(output.replies()).isEmpty();
                softly.assertThat(output.pageNumber()).isEqualTo(PaginationConstants.PAGE_ONE);
                softly.assertThat(output.pageSize()).isEqualTo(PaginationConstants.DEFAULT_PAGE_SIZE);
                softly.assertThat(output.totalElements()).isEqualTo(2);
                softly.assertThat(output.totalPages()).isEqualTo(1);
                softly.assertThat(output.lastPage()).isTrue();
            });
            assertThat(persistenceQueries.threadState())
                    .as("Reading threads or replies must not mutate committed rows or outbox")
                    .isEqualTo(beforeRead);
        }
    }

    @Nested
    @DisplayName("Delete thread reply tests:")
    class DeleteThreadReplyTests {

        private UUID seededThreadId;
        private Instant earliestReplyDate = TimeConstants.ONE_HOUR_AGO.plus(10, java.time.temporal.ChronoUnit.MINUTES);
        private Instant middleReplyDate = TimeConstants.ONE_HOUR_AGO.plus(20, java.time.temporal.ChronoUnit.MINUTES);
        private Instant latestReplyDate = TimeConstants.NOW;

        /**
         * Service-created replies all share the fixed clock, which cannot distinguish lastActivity
         * recomputation, so counter cases seed rows directly with distinct reply dates.
         */
        private List<UUID> seedThreadWithDatedReplies(int replyCount) {
            Event event = requirePresent(eventRepository.findById(savedEventId), "Expected event to exist");
            User firstUser = userRepository.findByEmail(UserConstants.FIRST_USER_EMAIL).orElseThrow(UserNotFoundException::new);

            Thread thread = ThreadTestBuilder.firstThread()
                    .id(null)
                    .event(event)
                    .owner(firstUser)
                    .createDate(TimeConstants.ONE_HOUR_AGO)
                    .lastUpdate(TimeConstants.ONE_HOUR_AGO)
                    .lastActivity(replyCount == 0 ? TimeConstants.ONE_HOUR_AGO : latestReplyDate)
                    .build();
            thread.setReplyCount(replyCount);
            Thread savedThread = threadRepository.saveAndFlush(thread);
            seededThreadId = savedThread.getId();

            List<Instant> dates = replyCount == 1
                    ? List.of(latestReplyDate)
                    : List.of(earliestReplyDate, middleReplyDate, latestReplyDate);
            List<UUID> replyIds = new ArrayList<>();
            for (Instant date : dates.subList(0, replyCount)) {
                ThreadReply reply = ThreadReplyTestBuilder.firstReply()
                        .id(null)
                        .thread(savedThread)
                        .replier(firstUser)
                        .replyDate(date)
                        .lastUpdate(date)
                        .build();
                replyIds.add(threadReplyRepository.saveAndFlush(reply).getId());
            }
            // Drop the managed Thread snapshot so the service's counter update cannot trip optimistic locking at test cleanup.
            entityManager.clear();
            return replyIds;
        }

        private Thread storedThread() {
            return requirePresent(threadRepository.findById(seededThreadId), "Expected thread to exist");
        }

        @Test
        @DisplayName("When deleting reply should delete it and decrement reply count when performing user is the replier")
        public void whenDeletingReplyShouldDeleteItAndDecrementReplyCountWhenPerformingUserIsTheReplier() {
            List<UUID> replyIds = seedThreadWithDatedReplies(3);

            authHelper.setupSecurityContextForFirstUser();
            threadReplyService.deleteThreadReplyInEventThread(savedEventId, seededThreadId, replyIds.get(0));

            assertThat(threadReplyRepository.findById(replyIds.get(0))).isEmpty();
            assertThat(storedThread().getReplyCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("When deleting latest reply should recompute thread last activity from remaining replies")
        public void whenDeletingLatestReplyShouldRecomputeThreadLastActivityFromRemainingReplies() {
            List<UUID> replyIds = seedThreadWithDatedReplies(3);
            long versionBefore = storedThread().getVersion();

            authHelper.setupSecurityContextForFirstUser();
            threadReplyService.deleteThreadReplyInEventThread(savedEventId, seededThreadId, replyIds.get(2));

            assertThat(storedThread().getLastActivity()).isEqualTo(middleReplyDate);
            assertThat(storedThread().getReplyCount()).isEqualTo(2);
            assertThat(storedThread().getVersion()).isEqualTo(versionBefore + 1);
        }

        @Test
        @DisplayName("When deleting earliest reply should keep thread last activity unchanged")
        public void whenDeletingEarliestReplyShouldKeepThreadLastActivityUnchanged() {
            List<UUID> replyIds = seedThreadWithDatedReplies(3);

            authHelper.setupSecurityContextForFirstUser();
            threadReplyService.deleteThreadReplyInEventThread(savedEventId, seededThreadId, replyIds.get(0));

            assertThat(storedThread().getLastActivity()).isEqualTo(latestReplyDate);
            assertThat(storedThread().getReplyCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("When deleting only reply should reset last activity to thread creation date")
        public void whenDeletingOnlyReplyShouldResetLastActivityToThreadCreationDate() {
            List<UUID> replyIds = seedThreadWithDatedReplies(1);

            authHelper.setupSecurityContextForFirstUser();
            threadReplyService.deleteThreadReplyInEventThread(savedEventId, seededThreadId, replyIds.get(0));

            assertThat(storedThread().getReplyCount()).isZero();
            assertThat(storedThread().getLastActivity()).isEqualTo(TimeConstants.ONE_HOUR_AGO);
        }

        @Test
        @DisplayName("When deleting reply should not decrement reply count below zero")
        public void whenDeletingReplyShouldNotDecrementReplyCountBelowZero() {
            // Seed a thread whose counter is already stale (0) but still has a deletable reply row.
            Event event = requirePresent(eventRepository.findById(savedEventId), "Expected event to exist");
            User firstUser = userRepository.findByEmail(UserConstants.FIRST_USER_EMAIL).orElseThrow(UserNotFoundException::new);
            Thread thread = ThreadTestBuilder.firstThread()
                    .id(null).event(event).owner(firstUser)
                    .createDate(TimeConstants.ONE_HOUR_AGO).lastUpdate(TimeConstants.ONE_HOUR_AGO)
                    .lastActivity(latestReplyDate).build();
            thread.setReplyCount(0);
            Thread savedThread = threadRepository.saveAndFlush(thread);
            ThreadReply reply = ThreadReplyTestBuilder.firstReply()
                    .id(null).thread(savedThread).replier(firstUser)
                    .replyDate(latestReplyDate).lastUpdate(latestReplyDate).build();
            threadReplyRepository.saveAndFlush(reply);
            entityManager.clear();

            authHelper.setupSecurityContextForFirstUser();
            threadReplyService.deleteThreadReplyInEventThread(savedEventId, savedThread.getId(), reply.getId());

            Thread afterDelete = requirePresent(threadRepository.findById(savedThread.getId()), "Expected thread to exist");
            assertThat(afterDelete.getReplyCount()).isZero();
            assertThat(afterDelete.getLastActivity()).isEqualTo(TimeConstants.ONE_HOUR_AGO);
        }

        @Test
        @DisplayName("When deleting reply should delete it when performing user is the event owner but not the replier")
        public void whenDeletingReplyShouldDeleteItWhenPerformingUserIsTheEventOwnerButNotTheReplier() {
            testDataInitializer.addSecondUserToAttendees(savedEventId);
            UUID replyId = testDataInitializer.setupThreadReplyInThreadBySecondUser(savedEventId, savedThreadId);

            authHelper.setupSecurityContextForFirstUser();
            threadReplyService.deleteThreadReplyInEventThread(savedEventId, savedThreadId, replyId);

            assertThat(threadReplyRepository.findById(replyId)).isEmpty();
        }

        @Test
        @DisplayName("When deleting reply should preserve notifications and deliveries")
        public void whenDeletingReplyShouldPreserveNotificationsAndDeliveries() {
            UUID replyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, savedThreadId);
            var beforeOperation = persistenceQueries.threadState();

            authHelper.setupSecurityContextForFirstUser();
            threadReplyService.deleteThreadReplyInEventThread(savedEventId, savedThreadId, replyId);

            var afterOperation = persistenceQueries.threadState();
            assertThat(afterOperation.get("notifications")).isEqualTo(beforeOperation.get("notifications"));
            assertThat(afterOperation.get("deliveries")).isEqualTo(beforeOperation.get("deliveries"));
        }

        @Test
        @DisplayName("When deleting reply should throw EventNotFoundException if there is no event with given id")
        public void whenDeletingReplyShouldThrowEventNotFoundExceptionIfThereIsNoEventWithGivenId() {
            UUID replyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, savedThreadId);
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.deleteThreadReplyInEventThread(EventConstants.NOT_EXISTING_EVENT_ID, savedThreadId, replyId))
                    .isInstanceOf(EventNotFoundException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When deleting reply should throw NotEventAttendeeException if performing user does not attend event")
        public void whenDeletingReplyShouldThrowNotEventAttendeeExceptionIfPerformingUserDoesNotAttendEvent() {
            UUID replyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, savedThreadId);
            authHelper.setupSecurityContextForSecondUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.deleteThreadReplyInEventThread(savedEventId, savedThreadId, replyId))
                    .isInstanceOf(NotEventAttendeeException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When deleting reply should throw ThreadNotFoundInEventException if there is no thread with given id in event")
        public void whenDeletingReplyShouldThrowThreadNotFoundInEventExceptionIfThereIsNoThreadWithGivenIdInEvent() {
            UUID replyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, savedThreadId);
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.deleteThreadReplyInEventThread(savedEventId, ThreadConstants.NOT_EXISTING_THREAD_ID, replyId))
                    .isInstanceOf(ThreadNotFoundInEventException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When deleting reply should throw ReplyNotFoundInThreadException if there is no reply with given id in thread")
        public void whenDeletingReplyShouldThrowReplyNotFoundInThreadExceptionIfThereIsNoReplyWithGivenIdInThread() {
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.deleteThreadReplyInEventThread(savedEventId, savedThreadId, ThreadReplyConstants.NOT_EXISTING_REPLY_ID))
                    .isInstanceOf(ReplyNotFoundInThreadException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When deleting reply should throw ReplyNotFoundInThreadException if reply belongs to a different thread")
        public void whenDeletingReplyShouldThrowReplyNotFoundInThreadExceptionIfReplyBelongsToDifferentThread() {
            UUID otherThreadId = testDataInitializer.setupThreadInEventByFirstUser(savedEventId);
            UUID replyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, otherThreadId);
            authHelper.setupSecurityContextForFirstUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.deleteThreadReplyInEventThread(savedEventId, savedThreadId, replyId))
                    .isInstanceOf(ReplyNotFoundInThreadException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When deleting reply should throw NotThreadReplyOwnerException if performing user is neither replier nor event owner")
        public void whenDeletingReplyShouldThrowNotThreadReplyOwnerExceptionIfPerformingUserIsNeitherReplierNorEventOwner() {
            UUID replyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, savedThreadId);
            testDataInitializer.addSecondUserToAttendees(savedEventId);
            authHelper.setupSecurityContextForSecondUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.deleteThreadReplyInEventThread(savedEventId, savedThreadId, replyId))
                    .isInstanceOf(NotThreadReplyOwnerException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When deleting reply should throw NotThreadReplyOwnerException when performing user is only the thread owner")
        public void whenDeletingReplyShouldThrowNotThreadReplyOwnerExceptionWhenPerformingUserIsOnlyTheThreadOwner() {
            // Thread created by second user; reply by first user; second user is thread owner but neither replier nor event owner.
            testDataInitializer.addSecondUserToAttendees(savedEventId);
            UUID secondUserThreadId = testDataInitializer.setupThreadInEventBySecondUser(savedEventId);
            UUID replyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(savedEventId, secondUserThreadId);
            authHelper.setupSecurityContextForSecondUser();

            var beforeOperation = persistenceQueries.threadState();

            assertThatThrownBy(() -> threadReplyService.deleteThreadReplyInEventThread(savedEventId, secondUserThreadId, replyId))
                    .isInstanceOf(NotThreadReplyOwnerException.class);
            assertThat(persistenceQueries.threadState())
                    .as("Rejected operation must preserve committed rows and outbox")
                    .isEqualTo(beforeOperation);
        }

        @Test
        @DisplayName("When deleting reply should delete it even if the event has already happened")
        public void whenDeletingReplyShouldDeleteItEvenIfTheEventHasAlreadyHappened() {
            User firstUser = userRepository.findByEmail(UserConstants.FIRST_USER_EMAIL).orElseThrow(UserNotFoundException::new);
            City city = cityRepository.findByExternalId(CitiesConstants.WARSAW_EXTERNAL_ID)
                    .orElseGet(() -> cityRepository.saveAndFlush(CityTestBuilder.warsaw().id(null).build()));
            UUID pastEventId = eventRepository.saveAndFlush(
                    EventTestBuilder.pastEvent().id(null).city(city).owner(firstUser).build()).getId();
            UUID pastThreadId = testDataInitializer.setupThreadInEventByFirstUser(pastEventId);
            UUID replyId = testDataInitializer.setupThreadReplyInThreadByFirstUser(pastEventId, pastThreadId);

            authHelper.setupSecurityContextForFirstUser();
            threadReplyService.deleteThreadReplyInEventThread(pastEventId, pastThreadId, replyId);

            assertThat(threadReplyRepository.findById(replyId)).isEmpty();
        }
    }
}
