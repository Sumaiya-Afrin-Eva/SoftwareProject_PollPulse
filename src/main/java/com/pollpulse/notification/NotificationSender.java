package com.pollpulse.notification;

/**
 * Delivers a notification that has already been saved.
 *
 * <p>Adapter pattern: {@link NotificationService} only talks to this interface, and
 * each implementation adapts it to one delivery channel (in-app, e-mail, ...). The
 * delivery channel can therefore change, or be mocked in tests, without touching the
 * service. The active implementation is chosen with the
 * {@code app.notifications.channel} property.
 */
public interface NotificationSender {

    void send(Notification notification);
}
