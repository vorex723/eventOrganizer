package com.mazurek.eventOrganizer.notification.service;

import com.mazurek.eventOrganizer.notification.domain.*;
import com.mazurek.eventOrganizer.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
public class NotificationCommandServiceImpl implements NotificationCommandService {

    private final NotificationRepository notificationRepository;
    private final NotificationTemplateService notificationTemplateService;
    private final NotificationDeliveryService notificationDeliveryService;
    private final Clock clock;

    @Override
    public void notifyPrivateMessage(UUID conversationId, UUID recipientId, String senderFullName) {
        NotificationTemplate notificationTemplate = notificationTemplateService.buildPrivateMessage(senderFullName);

        NotificationResourceReference resourceReference = NotificationResourceReference
                .direct(
                        NotificationResourceType.CONVERSATION,
                        conversationId);

        List<Notification> notifications = createNotifications(
                List.of(recipientId),
                notificationTemplate,
                resourceReference
        );

        createDeliveries(notifications);
    }

    @Override
    public void notifyThreadReply(UUID eventId, UUID threadId, UUID recipientId, String replierFullName) {
        NotificationTemplate notificationTemplate = notificationTemplateService.buildThreadReply(replierFullName);

        NotificationResourceReference resourceReference = NotificationResourceReference
                .nested(
                        NotificationResourceType.THREAD,
                        threadId,
                        NotificationResourceType.EVENT,
                        eventId
                );

        List<Notification> notifications = createNotifications(
                List.of(recipientId),
                notificationTemplate,
                resourceReference
        );

        createDeliveries(notifications);
    }

    @Override
    public void notifyEventUpdated(UUID eventId, Collection<UUID> recipientIds, String eventName) {
        NotificationTemplate notificationTemplate = notificationTemplateService.buildEventUpdate(eventName);

        NotificationResourceReference resourceReference = NotificationResourceReference
                .direct(
                        NotificationResourceType.EVENT,
                        eventId);

        List<Notification> notifications = createNotifications(
                recipientIds,
                notificationTemplate,
                resourceReference
        );

        createDeliveries(notifications);
    }

    @Override
    public void notifyEventCancelled(UUID eventId, Collection<UUID> recipientIds, String eventName) {
        NotificationTemplate notificationTemplate = notificationTemplateService.buildEventCancelled(eventName);

        NotificationResourceReference resourceReference = NotificationResourceReference
                .direct(
                        NotificationResourceType.EVENT,
                        eventId);

        List<Notification> notifications = createNotifications(
                recipientIds,
                notificationTemplate,
                resourceReference
        );

        createDeliveries(notifications);
    }

    @Override
    public void notifyNewEventFile(UUID eventId, UUID fileId, Collection<UUID> recipientIds, String uploaderFullName) {
        NotificationTemplate notificationTemplate = notificationTemplateService.buildNewEventFile(uploaderFullName);

        NotificationResourceReference resourceReference = NotificationResourceReference
                .nested(
                        NotificationResourceType.FILE,
                        fileId,
                        NotificationResourceType.EVENT,
                        eventId
                        );

        List<Notification> notifications = createNotifications(
                recipientIds,
                notificationTemplate,
                resourceReference
        );

        createDeliveries(notifications);
    }

    @Override
    public void notifyNewEventThread(UUID eventId, UUID threadId, Collection<UUID> recipientIds, String creatorFullName) {
        NotificationTemplate notificationTemplate = notificationTemplateService.buildNewEventThread(creatorFullName);

        NotificationResourceReference resourceReference = NotificationResourceReference
                .nested(
                        NotificationResourceType.THREAD,
                        threadId,
                        NotificationResourceType.EVENT,
                        eventId
                        );

        List<Notification> notifications = createNotifications(
                recipientIds,
                notificationTemplate,
                resourceReference
        );

        createDeliveries(notifications);
    }

    private void createDeliveries(List<Notification> notifications){
        notifications.forEach(notificationDeliveryService::createDeliveries);
    }

    private List<Notification> createNotifications(
            Collection<UUID> recipientIds,
            NotificationTemplate template,
            NotificationResourceReference resourceReference
    ) {
        Instant notificationCreateTime = clock.instant();

        List<Notification> notifications = recipientIds.stream().distinct().map(recipientId ->
                Notification.builder()
                        .recipientId(recipientId)
                        .title(template.title())
                        .body(template.body())
                        .resourceType(resourceReference.resourceType())
                        .resourceId(resourceReference.resourceId())
                        .parentResourceType(resourceReference.parentResourceType())
                        .parentResourceId(resourceReference.parentResourceId())
                        .createdAt(notificationCreateTime)
                        .readAt(null)
                        .build())
                .toList();
        if (notifications.isEmpty())
            return List.of();

        List<Notification> persistedNotifications = notificationRepository.saveAll(notifications);
        notificationRepository.flush();
        return persistedNotifications;
    }
}
