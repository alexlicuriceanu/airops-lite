package airops.simulation;

import java.time.Duration;

/**
 * Checks shared by the disruptions.
 */
final class Durations {

    private Durations() {
        // static methods only
    }

    static void requirePositive(Duration duration) {
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException("A disruption must last longer than zero minutes");
        }
    }
}
