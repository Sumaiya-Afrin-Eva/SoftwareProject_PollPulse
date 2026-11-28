package com.pollpulse.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.pollpulse.exception.ResourceNotFoundException;
import com.pollpulse.user.User;
import com.pollpulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockMakers;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final String OWNER_EMAIL = "owner@pollpulse.test";
    private static final String OTHER_EMAIL = "other@pollpulse.test";

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private NotificationRepository notificationRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private UserRepository userRepository;

    @Mock(mockMaker = MockMakers.SUBCLASS)
    private NotificationSender notificationSender;

    private NotificationService notificationService;
    private User owner;
    private User other;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(notificationRepository, userRepository, notificationSender);
        owner = newUser(1L, OWNER_EMAIL);
        other = newUser(2L, OTHER_EMAIL);
    }

    @Test
    void shouldSaveAndSendOnce_whenNotifyingUser() {
        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        notificationService.notifyUser(owner, NotificationType.GENERAL, "Welcome to PollPulse");

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(saved.capture());
        assertSame(owner, saved.getValue().getUser());
        assertEquals(NotificationType.GENERAL, saved.getValue().getType());
        assertEquals("Welcome to PollPulse", saved.getValue().getMessage());
        assertFalse(saved.getValue().isRead());
        verify(notificationSender, times(1)).send(saved.getValue());
    }

    @Test
    void shouldThrowNotFound_whenMarkingAnotherUsersNotification() {
        Notification ownersNotification = new Notification(owner, NotificationType.GENERAL, "Private message");
        when(userRepository.findByEmailIgnoreCase(OTHER_EMAIL)).thenReturn(Optional.of(other));
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(ownersNotification));

        assertThrows(ResourceNotFoundException.class,
                () -> notificationService.markRead(OTHER_EMAIL, 10L));
        assertFalse(ownersNotification.isRead());
    }

    @Test
    void shouldReturnUnreadCount_whenUserHasUnreadNotifications() {
        when(userRepository.findByEmailIgnoreCase(OWNER_EMAIL)).thenReturn(Optional.of(owner));
        when(notificationRepository.countByUserIdAndReadFalse(1L)).thenReturn(3L);

        assertEquals(3L, notificationService.unreadCount(OWNER_EMAIL));
    }

    private static User newUser(Long id, String email) {
        User user = new User();
        user.setId(id);
        user.setName("User " + id);
        user.setEmail(email);
        return user;
    }
}
