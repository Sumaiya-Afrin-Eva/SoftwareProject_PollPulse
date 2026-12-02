package com.pollpulse.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Default channel. The notification row is already stored, which is all the in-app
 * inbox needs, so this sender only records a debug line.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.channel", havingValue = "in-app", matchIfMissing = true)
public class InAppNotificationSender implements NotificationSender {

    private static final Logger logger = LoggerFactory.getLogger(InAppNotificationSender.class);

    @Override
    public void send(Notification notification) {
        logger.debug("In-app notification {} ({}) stored for user {}",
                notification.getId(), notification.getType(), notification.getUser().getId());
    }
}
