package airops.network;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * A flight that took place, with the times at which it really left and arrived.
 *
 * @param cause the main reason for the delay; present exactly when the flight arrived late
 */
public record OperatedFlight(Flight flight, ZonedDateTime actualDeparture, ZonedDateTime actualArrival,
                             Optional<DelayCause> cause) implements FlightOutcome {

    public OperatedFlight {
        Objects.requireNonNull(flight, "flight");
        Objects.requireNonNull(actualDeparture, "actualDeparture");
        Objects.requireNonNull(cause, "cause");
        if (!actualArrival.isAfter(actualDeparture)) {
            throw new IllegalArgumentException("Flight " + flight.number() + " must arrive after it departs");
        }
        boolean late = actualArrival.isAfter(flight.scheduledArrival());
        if (late && cause.isEmpty()) {
            throw new IllegalArgumentException("Flight " + flight.number() + " arrived late, but has no delay cause");
        }
        if (!late && cause.isPresent()) {
            throw new IllegalArgumentException("Flight " + flight.number() + " has a delay cause, but was not late");
        }
    }

    /**
     * How late the flight arrived, or zero if it arrived on schedule or early.
     */
    public Duration arrivalDelay() {
        Duration difference = Duration.between(flight.scheduledArrival(), actualArrival);
        return difference.isNegative() ? Duration.ZERO : difference;
    }

    /**
     * The real time from leaving one gate to reaching the other.
     */
    public Duration actualBlockTime() {
        return Duration.between(actualDeparture, actualArrival);
    }
}
