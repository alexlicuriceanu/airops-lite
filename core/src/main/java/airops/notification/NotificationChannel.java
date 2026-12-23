package airops.notification;

/**
 * A way to reach passengers, such as e-mail or an app. It is used by several threads at the same time.
 */
@FunctionalInterface
public interface NotificationChannel {

    void deliver(Notification notification);
}
