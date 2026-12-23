package airops.simulation;

import java.time.Duration;
import java.time.Instant;

import airops.network.DelayCause;

/**
 * A flight needs extra time before it can leave, for example to load late baggage.
 * It has no effect if the flight has already left.
 */
public record FlightDelay(Instant time, String flightNumber, Duration extraTime, DelayCause cause)
        implements Disruption {

    public FlightDelay {
        Durations.requirePositive(extraTime);
    }
}
