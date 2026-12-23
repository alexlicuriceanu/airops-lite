package airops.simulation;

import java.time.Duration;
import java.time.Instant;

import airops.network.DelayCause;

/**
 * No flight can leave from or land at an airport for some time.
 */
public record AirportClosure(Instant time, String airportCode, Duration duration, DelayCause cause)
        implements Disruption {

    public AirportClosure {
        Durations.requirePositive(duration);
    }

    public Instant end() {
        return time.plus(duration);
    }
}
