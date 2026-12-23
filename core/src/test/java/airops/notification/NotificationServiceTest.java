package airops.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * No test depends on how fast the threads are: where the order matters, they wait for each other.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class NotificationServiceTest {

    private final Queue<Notification> delivered = new ConcurrentLinkedQueue<>();

    @Test
    void closingDeliversEverythingFirst() throws InterruptedException {
        Set<Notification> sent = new HashSet<>();
        try (NotificationService service = new NotificationService(delivered::add, 4)) {
            // more than fit into the queue
            for (int i = 0; i < 1_000; i++) {
                Notification notification = notification(i);
                sent.add(notification);
                service.send(notification);
            }
        }

        assertEquals(1_000, delivered.size());
        assertEquals(sent, new HashSet<>(delivered));
    }

    @Test
    void theSenderDoesNotWaitForASlowChannel() throws InterruptedException {
        CountDownLatch channelMayGoOn = new CountDownLatch(1);
        NotificationService service = new NotificationService(notification -> {
            await(channelMayGoOn);
            delivered.add(notification);
        }, 1);

        service.send(notification(1));
        service.send(notification(2));
        assertEquals(0, delivered.size());

        channelMayGoOn.countDown();
        service.close();
        assertEquals(List.of(notification(1), notification(2)), List.copyOf(delivered));
    }

    @Test
    void severalNotificationsAreDeliveredAtTheSameTime() throws InterruptedException {
        // each delivery waits until the other two have started as well
        CountDownLatch allStarted = new CountDownLatch(3);
        try (NotificationService service = new NotificationService(notification -> {
            allStarted.countDown();
            await(allStarted);
            delivered.add(notification);
        }, 3)) {
            for (int i = 0; i < 3; i++) {
                service.send(notification(i));
            }
        }

        assertEquals(3, delivered.size());
    }

    @Test
    void aFailedDeliveryDoesNotStopTheOthers() throws InterruptedException {
        NotificationService service = new NotificationService(notification -> {
            if (notification.recipients() == 1) {
                throw new IllegalStateException("no connection");
            }
            delivered.add(notification);
        }, 1);
        for (int i = 0; i < 3; i++) {
            service.send(notification(i));
        }
        service.close();

        assertEquals(List.of(notification(0), notification(2)), List.copyOf(delivered));
        assertEquals(List.of(notification(1)), service.failed());
    }

    @Test
    void nothingCanBeSentAfterClosing() {
        NotificationService service = new NotificationService(delivered::add, 2);
        service.close();
        service.close();

        assertThrows(IllegalStateException.class, () -> service.send(notification(1)));
    }

    @Test
    void anInterruptedCloseStopsTheWorkersAtOnce() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        NotificationService service = new NotificationService(notification -> {
            started.countDown();
            await(new CountDownLatch(1));
        }, 1);
        service.send(notification(1));
        started.await();

        Thread.currentThread().interrupt();
        service.close();

        assertTrue(Thread.interrupted(), "the caller must still see the interruption");
        assertEquals(List.of(notification(1)), service.failed());
    }

    @Test
    void theNumberOfRecipientsCannotBeNegative() {
        assertThrows(IllegalArgumentException.class, () -> new Notification("T1", -1, "test"));
    }

    private static Notification notification(int number) {
        return new Notification("T" + number, number, "test");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException("interrupted", e);
        }
    }
}
