package com.pollpulse.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stand-in for a real e-mail channel: it writes the e-mail it would send to the log.
 * Enable it with {@code app.notifications.channel=email}.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.channel", havingValue = "email")
public class LoggingEmailNotificationSender implements NotificationSender {

    private static final Logger logger = LoggerFactory.getLogger(LoggingEmailNotificationSender.class);

    @Override
    public void send(Notification notification) {
        logger.info("[fake e-mail] to={} subject=\"PollPulse: {}\" body=\"{}\"",
                notification.getUser().getEmail(), notification.getType(), notification.getMessage());
    }
}
