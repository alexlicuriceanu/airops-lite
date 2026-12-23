package airops.simulation;

import java.time.Duration;
import java.time.Instant;

/**
 * Whether an aircraft can be used at a certain moment of the simulation.
 */
final class AircraftStatus {

    private boolean flying;
    private Duration repairAfterLanding = Duration.ZERO;
    private Instant availableFrom = Instant.MIN;

    Instant availableFrom() {
        return availableFrom;
    }

    void takeOff() {
        flying = true;
    }

    void land(Instant time) {
        flying = false;
        groundUntil(time.plus(repairAfterLanding));
        repairAfterLanding = Duration.ZERO;
    }

    void needsRepair(Instant time, Duration repairTime) {
        if (flying) {
            repairAfterLanding = repairAfterLanding.plus(repairTime);
        } else {
            groundUntil(time.plus(repairTime));
        }
    }

    void groundUntil(Instant time) {
        if (time.isAfter(availableFrom)) {
            availableFrom = time;
        }
    }
}
