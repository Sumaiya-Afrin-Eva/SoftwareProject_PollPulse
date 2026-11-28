package com.pollpulse.notification;

import java.util.Collection;
import java.util.List;

import com.pollpulse.exception.PageResponse;
import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final NotificationSender notificationSender;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            NotificationSender notificationSender) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.notificationSender = notificationSender;
    }

    @Transactional
    public void notifyUser(User user, NotificationType type, String message) {
        Notification saved = notificationRepository.save(new Notification(user, type, fit(message)));
        notificationSender.send(saved);
    }

    @Transactional
    public void notifyUsers(Collection<User> users, NotificationType type, String message) {
        if (users.isEmpty()) {
            return;
        }
        String text = fit(message);
        List<Notification> saved = notificationRepository.saveAll(
                users.stream().map(user -> new Notification(user, type, text)).toList());
        saved.forEach(notificationSender::send);
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> listForUser(String email, boolean unreadOnly, Pageable pageable) {
        Long userId = findUser(email).getId();
        var page = unreadOnly
                ? notificationRepository.findByUserIdAndReadFalse(userId, pageable)
                : notificationRepository.findByUserId(userId, pageable);
        return PageResponse.from(page.map(NotificationResponse::from));
    }

    @Transactional(readOnly = true)
    public long unreadCount(String email) {
        return notificationRepository.countByUserIdAndReadFalse(findUser(email).getId());
    }

    @Transactional
    public void markRead(String email, Long notificationId) {
        Long userId = findUser(email).getId();
        // Someone else's notification is reported as missing, so ids cannot be probed.
        Notification notification = notificationRepository.findById(notificationId)
                .filter(found -> found.getUser().getId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.markRead();
    }

    @Transactional
    public void markAllRead(String email) {
        notificationRepository.findByUserIdAndReadFalse(findUser(email).getId())
                .forEach(Notification::markRead);
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private static String fit(String message) {
        if (message.length() <= Notification.MAX_MESSAGE_LENGTH) {
            return message;
        }
        return message.substring(0, Notification.MAX_MESSAGE_LENGTH - 3) + "...";
    }
}
