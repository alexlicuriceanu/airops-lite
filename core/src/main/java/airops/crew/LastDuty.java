package airops.crew;

import java.time.Duration;
import java.time.Instant;

/**
 * The most recent duty of a crew member, which decides how long the rest before the next one must be.
 */
public record LastDuty(Instant end, Duration length) {

    public LastDuty {
        if (length.isNegative()) {
            throw new IllegalArgumentException("A duty cannot have a negative length");
        }
    }
}
