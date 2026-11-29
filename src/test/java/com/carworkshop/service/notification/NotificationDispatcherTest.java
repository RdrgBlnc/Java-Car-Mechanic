package com.carworkshop.service.notification;

import com.carworkshop.model.enums.NotificationType;
import com.carworkshop.repository.NotificationLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationDispatcherTest {

    @Mock NotificationSender dbSender;
    @Mock NotificationSender consoleSender;
    @Mock NotificationLogRepository notificationLogRepository;

    private NotificationDispatcher dispatcher;
    private final Notification carReady = new Notification(NotificationType.CAR_READY, "RO-1001",
            "John Smith", "john@example.com", "Your car is ready", "Your Seat Leon is ready");

    @BeforeEach
    void setUp() {
        when(dbSender.channel()).thenReturn("DB");
        when(consoleSender.channel()).thenReturn("CONSOLE");
        dispatcher = new NotificationDispatcher(List.of(dbSender, consoleSender), notificationLogRepository);
    }

    @Test
    void newNotificationGoesThroughEverySenderInOrder() {
        boolean sent = dispatcher.dispatch(carReady);

        assertThat(sent).isTrue();
        InOrder order = inOrder(dbSender, consoleSender);
        order.verify(dbSender).send(carReady);
        order.verify(consoleSender).send(carReady);
    }

    @Test
    void alreadySentNotificationIsNotSentAgain() {
        when(notificationLogRepository.existsByTypeAndReferenceCode(NotificationType.CAR_READY, "RO-1001"))
                .thenReturn(true);

        boolean sent = dispatcher.dispatch(carReady);

        assertThat(sent).isFalse();
        verify(dbSender, never()).send(any());
        verify(consoleSender, never()).send(any());
    }

    @Test
    void aFailingSenderDoesNotStopTheOthers() {
        doThrow(new IllegalStateException("SMTP down")).when(dbSender).send(any());

        dispatcher.dispatch(carReady);

        verify(consoleSender).send(carReady);
    }

    @Test
    void listsTheChannelsInUse() {
        assertThat(dispatcher.channels()).containsExactly("DB", "CONSOLE");
    }
}
