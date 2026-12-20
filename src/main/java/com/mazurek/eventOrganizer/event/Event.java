package com.mazurek.eventOrganizer.event;

import com.mazurek.eventOrganizer.common.EntityIdentity;
import com.mazurek.eventOrganizer.city.City;
import com.mazurek.eventOrganizer.file.File;
import com.mazurek.eventOrganizer.tag.Tag;
import com.mazurek.eventOrganizer.thread.Thread;
import com.mazurek.eventOrganizer.user.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.Instant;
import java.util.*;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Size(max = 255)
    @NotBlank
    @Column(nullable = false, length = 255)
    private String name;
    @Size(max = 255)
    @NotBlank
    @Column(nullable = false, length = 255)
    private String shortDescription;


    @NotBlank
    @Column(columnDefinition = "text", nullable = false)
    private String longDescription;
    @NotNull
    @Column(nullable = false)
    private Instant createDate;
    @NotNull
    @Column(nullable = false)
    private Instant lastUpdate;
    @NotNull
    @Column(nullable = false)
    private Instant eventStartDate;
    @Positive
    @Column(nullable = true)
    private Integer maxAttendees;

    @NotNull
    @ManyToOne(optional = false)
    @JoinColumn(name = "city_id", nullable = false)
    private City city;
    @Size(max = 255)
    @NotBlank
    @Column(nullable = false, length = 255)
    private String exactAddress;
    @ManyToOne
    @JoinColumn(name = "user_id")
    private User owner;

    @Builder.Default
    @ManyToMany
    @JoinTable(name = "event_user", joinColumns = @JoinColumn(name = "event_id", nullable = false), inverseJoinColumns = @JoinColumn(name = "user_id", nullable = false))
    private Set<User> attendees = new HashSet<>();

    @PositiveOrZero
    @Builder.Default
    @Column(nullable = false)
    private int attendeeCount = 0;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    @Column(nullable = false, length = 20)
    private EventStatus status = EventStatus.SCHEDULED;

    @Builder.Default
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "event_tag", joinColumns = @JoinColumn(name = "event_id", nullable = false), inverseJoinColumns = @JoinColumn(name = "tag_id", nullable = false))
    private Set<Tag> tags = new HashSet<>();

    @Builder.Default
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Set<Thread> threads = new HashSet<>();

    @Builder.Default
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<File> files = new HashSet<>();

    public void addAttendee(User user) {
        if (attendees.contains(user))
            return;
        attendees.add(user);
        attendeeCount++;
    }

    public void removeAttendee(User user) {
        if (!attendees.contains(user))
            return;
        attendees.remove(user);
        attendeeCount--;
    }

    public void setTags(Set<Tag> newTags) {
        Set<Tag> incoming = newTags != null ? new HashSet<>(newTags) : Collections.emptySet();

        this.tags.retainAll(incoming);
        this.tags.addAll(incoming);
    }

    public void addTag(Tag tag) {
        this.tags.add(tag);
    }

    public void removeTag(Tag tag) {
        this.tags.remove(tag);
    }

    public boolean isOwnedBy(User user) {
        return owner != null && owner.equals(user);
    }

    public boolean isUserAttendeeOrOwner(User user) {
        return this.attendees.contains(user) || isOwnedBy(user);
    }

    public void addThread(Thread thread) {
        Objects.requireNonNull(thread, "thread");
        if (thread.getEvent() != null && !equals(thread.getEvent())) {
            throw new IllegalArgumentException("Thread already belongs to another event");
        }
        this.threads.add(thread);
        thread.setEvent(this);
    }

    public void removeThread(Thread thread) {
        if (this.threads.remove(thread) && equals(thread.getEvent())) {
            thread.setEvent(null);
        }
    }

    public void addFile(File file) {
        Objects.requireNonNull(file, "file");
        if (file.getEvent() != null && !equals(file.getEvent())) {
            throw new IllegalArgumentException("File already belongs to another event");
        }
        this.files.add(file);
        file.setEvent(this);
    }

    public void removeFile(File file) {
        if (this.files.remove(file) && equals(file.getEvent())) {
            file.setEvent(null);
        }
    }

    public boolean hadPlace(Instant now) {
        return eventStartDate.isBefore(now);
    }

    public boolean isCancelled() {
        return status == EventStatus.CANCELLED;
    }

    public void cancel(Instant now) {
        this.status = EventStatus.CANCELLED;
        this.lastUpdate = now;
    }

    public boolean containsThread(Thread thread) {
        return this.threads.contains(thread);
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || EntityIdentity.persistentClass(this) != EntityIdentity.persistentClass(o)) {
            return false;
        }
        Event other = (Event) o;
        Object identifier = EntityIdentity.identifier(this, this::getId);
        return identifier != null && identifier.equals(EntityIdentity.identifier(other, other::getId));
    }

    @Override
    public final int hashCode() {
        return Event.class.hashCode();
    }


}
