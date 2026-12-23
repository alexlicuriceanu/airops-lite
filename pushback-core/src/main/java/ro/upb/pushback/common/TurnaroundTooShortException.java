package ro.upb.pushback.common;

import java.time.Duration;

/**
 * An aircraft has less time on the ground between two flights than its type needs.
 * The available time is negative when the two flights overlap.
 */
public final class TurnaroundTooShortException extends SchedulingException {

    private static final long serialVersionUID = 1L;

    private final String flightNumber;
    private final Duration available;
    private final Duration required;

    /**
     * @param flightNumber the flight that would leave too early
     */
    public TurnaroundTooShortException(String tailNumber, String flightNumber, Duration available, Duration required) {
        super("Aircraft %s has %d min on the ground before flight %s, but needs %d min"
                .formatted(tailNumber, available.toMinutes(), flightNumber, required.toMinutes()));
        this.flightNumber = flightNumber;
        this.available = available;
        this.required = required;
    }

    public String flightNumber() {
        return flightNumber;
    }

    public Duration available() {
        return available;
    }

    public Duration required() {
        return required;
    }
}
