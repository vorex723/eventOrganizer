package com.mazurek.eventOrganizer.event;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import com.mazurek.eventOrganizer.user.User;

public interface EventRepository extends JpaRepository<Event, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.id = :eventId")
    Optional<Event> findByIdForUpdate(@Param("eventId") UUID eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT event FROM Event event WHERE event.owner.id = :userId")
    List<Event> findAllOwnedByUserIdForUpdate(@Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT DISTINCT event FROM Event event JOIN event.attendees attendee WHERE attendee.id = :userId")
    List<Event> findAllAttendedByUserIdForUpdate(@Param("userId") UUID userId);

    Page<Event> findByOwnerId(UUID id, Pageable pageable);

    Page<Event> findByStatus(EventStatus status, Pageable pageable);

    Page<Event> findByStatusAndEventStartDateGreaterThan(EventStatus status, Instant now, Pageable pageable);

    Page<Event> findByCityIdAndStatus(UUID cityId, EventStatus status, Pageable pageable);

    Page<Event> findByCityIdAndStatusAndEventStartDateGreaterThan(UUID cityId, EventStatus status, Instant now, Pageable pageable);

    @Query(
            value = """
                    SELECT attendee
                    FROM Event event JOIN event.attendees attendee
                    WHERE event.id = :eventId
                    ORDER BY LOWER(attendee.firstName), LOWER(attendee.lastName), attendee.id
                    """,
            countQuery = """
                    SELECT COUNT(attendee)
                    FROM Event event JOIN event.attendees attendee
                    WHERE event.id = :eventId
                    """
    )
    Page<User> findAttendeesByEventId(@Param("eventId") UUID eventId, Pageable pageable);

    @Query("""
            SELECT attendee.id
            FROM Event event JOIN event.attendees attendee
            WHERE event.id = :eventId
            """)
    List<UUID> findAttendeeIdsByEventId(@Param("eventId") UUID eventId);

    @Query("SELECT e FROM Event e JOIN e.tags t WHERE t.id = :tagId AND e.status = :status")
    Page<Event> findByTagIdAndStatus(@Param("tagId") UUID tagId, @Param("status") EventStatus status, Pageable pageable);

    @Query("SELECT e FROM Event e JOIN e.tags t WHERE t.id = :tagId AND e.status = :status AND e.eventStartDate > :now")
    Page<Event> findByTagIdAndStatusAndEventStartDateGreaterThan(@Param("tagId") UUID tagId, @Param("status") EventStatus status, @Param("now") Instant now, Pageable pageable);

    @Query("SELECT e FROM Event e JOIN e.attendees u WHERE u.id = :id")
    Page<Event> findUserAttendingEventsByUserId(@Param("id") UUID id, Pageable pageable);

    @Query("SELECT e FROM Event e JOIN e.attendees u WHERE u.id = :id AND e.eventStartDate > :now AND e.status = :status")
    Page<Event> findUpcomingUserAttendingEventsByUserId(@Param("id") UUID id, @Param("now") Instant now, @Param("status") EventStatus status, Pageable pageable);

    @Query("SELECT e FROM Event e WHERE e.owner.id = :id AND e.eventStartDate > :now AND e.status = :status")
    Page<Event> findUpcomingEventsByOwnerId(@Param("id") UUID id, @Param("now") Instant now, @Param("status") EventStatus status, Pageable pageable);

    @Query("""
    SELECT CASE WHEN COUNT(DISTINCT e) > 0 THEN true ELSE false END
    FROM Event e
    LEFT JOIN e.attendees u
    WHERE e.id = :eventId
      AND (e.owner.id = :userId OR u.id = :userId)
    """)
    boolean isUserAttendeeOrOwner(@Param("userId") UUID userId, @Param("eventId") UUID eventId);
}
