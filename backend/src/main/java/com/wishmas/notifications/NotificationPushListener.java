package com.wishmas.notifications;

import com.wishmas.notifications.NotificationDtos.NotificationView;
import com.wishmas.notifications.NotificationDtos.Push;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Pushes new in-app notifications to the user's own queue once the storing transaction committed. */
@Component
class NotificationPushListener {

    static final String QUEUE = "/queue/notifications";
    private static final Logger log = LoggerFactory.getLogger(NotificationPushListener.class);

    record Created(UUID userId, NotificationView notification) {}

    private final SimpMessagingTemplate messaging;

    NotificationPushListener(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener
    public void onCreated(Created created) {
        if (created.notification() == null) {
            return;
        }
        try {
            messaging.convertAndSendToUser(created.userId().toString(), QUEUE, new Push("NOTIFICATION", created.notification()));
        } catch (RuntimeException ex) {
            log.warn("Notification push failed: {}", ex.getClass().getSimpleName());
        }
    }
}
