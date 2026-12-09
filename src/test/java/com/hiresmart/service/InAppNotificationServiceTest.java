package com.hiresmart.service;

import com.hiresmart.entity.InAppNotification;
import com.hiresmart.repository.InAppNotificationRepository;
import com.hiresmart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InAppNotificationServiceTest {
    @Mock private InAppNotificationRepository notificationRepository;
    @Mock private UserRepository userRepository;

    private InAppNotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new InAppNotificationService(notificationRepository, userRepository);
    }

    @Test
    void markReadUpdatesOnlyNotificationOwnedByAuthenticatedUser() {
        InAppNotification notification = new InAppNotification();
        when(notificationRepository.findByIdAndRecipient_Id(10L, 7L)).thenReturn(Optional.of(notification));

        notificationService.markRead(10L, 7L);

        assertNotNull(notification.getReadAt());
        verify(notificationRepository).save(notification);
    }

    @Test
    void markReadRejectsNotificationThatDoesNotBelongToAuthenticatedUser() {
        when(notificationRepository.findByIdAndRecipient_Id(10L, 7L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> notificationService.markRead(10L, 7L));

        verify(notificationRepository, never()).save(any(InAppNotification.class));
    }
}
