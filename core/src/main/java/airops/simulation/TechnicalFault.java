package airops.simulation;

import java.time.Duration;
import java.time.Instant;

/**
 * An aircraft needs a repair. If it is flying, the repair starts when it lands.
 */
public record TechnicalFault(Instant time, String tailNumber, Duration repairTime) implements Disruption {

    public TechnicalFault {
        Durations.requirePositive(repairTime);
    }
}
