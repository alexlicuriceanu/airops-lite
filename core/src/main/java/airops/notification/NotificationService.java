package airops.notification;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends notifications in the background, so that the sender does not have to wait for a slow channel. Senders put
 * them into a queue, and worker threads take them out and deliver them.
 */
public final class NotificationService implements AutoCloseable {

    /** When the queue is full, senders wait until there is room again. */
    private static final int QUEUE_CAPACITY = 100;

    private final NotificationChannel channel;
    private final int workers;
    private final ExecutorService executor;

    /** An empty element tells one worker to stop. */
    private final BlockingQueue<Optional<Notification>> queue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final List<Notification> failed = new CopyOnWriteArrayList<>();
    private boolean closed;

    /** Needed besides the interruption of the workers, because a channel may swallow that. */
    private volatile boolean stopAtOnce;

    public NotificationService(NotificationChannel channel, int workers) {
        this.channel = channel;
        this.workers = workers;
        this.executor = Executors.newFixedThreadPool(workers);
        for (int i = 0; i < workers; i++) {
            executor.execute(this::deliverUntilStopped);
        }
    }

    /**
     * Puts the notification into the queue.
     *
     * @throws IllegalStateException if the service is closed
     * @throws InterruptedException  if the thread is interrupted while it waits for room in the queue
     */
    public synchronized void send(Notification notification) throws InterruptedException {
        if (closed) {
            throw new IllegalStateException("The notification service is closed");
        }
        queue.put(Optional.of(notification));
    }

    private void deliverUntilStopped() {
        try {
            while (!stopAtOnce) {
                Optional<Notification> next = queue.take();
                if (next.isEmpty()) {
                    return;
                }
                deliver(next.get());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * One notification that cannot be delivered must not stop the worker.
     */
    private void deliver(Notification notification) {
        try {
            channel.deliver(notification);
        } catch (RuntimeException e) {
            failed.add(notification);
        }
    }

    /**
     * Accepts no new notifications, delivers those in the queue and stops the workers. If the thread is interrupted
     * while it waits, the workers are stopped at once.
     */
    @Override
    public void close() {
        stopWorkers();
        executor.close();
    }

    private synchronized void stopWorkers() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            for (int i = 0; i < workers; i++) {
                queue.put(Optional.empty());
            }
        } catch (InterruptedException e) {
            stopAtOnce = true;
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * The notifications that the channel could not deliver so far.
     */
    public List<Notification> failed() {
        return List.copyOf(failed);
    }
}
