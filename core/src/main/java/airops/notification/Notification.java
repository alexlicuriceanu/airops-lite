package airops.notification;

import java.util.Objects;

/**
 * A message to everyone who is booked on a flight.
 */
public record Notification(String flightNumber, int recipients, String message) {

    public Notification {
        Objects.requireNonNull(flightNumber, "flightNumber");
        Objects.requireNonNull(message, "message");
        if (recipients < 0) {
            throw new IllegalArgumentException("The number of recipients must not be negative");
        }
    }
}
