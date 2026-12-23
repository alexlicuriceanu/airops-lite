package airops.simulation;

import java.time.Duration;
import java.time.Instant;

import airops.fleet.Aircraft;

/**
 * Whether an aircraft can be used at a certain moment of the simulation.
 */
final class AircraftStatus {

    private final Aircraft aircraft;
    private boolean flying;
    private Duration repairAfterLanding = Duration.ZERO;
    private Instant availableFrom = Instant.MIN;

    AircraftStatus(Aircraft aircraft) {
        this.aircraft = aircraft;
    }

    Aircraft aircraft() {
        return aircraft;
    }

    Instant availableFrom() {
        return availableFrom;
    }

    boolean isFlying() {
        return flying;
    }

    /**
     * How long the repairs take that have to wait until the aircraft lands.
     */
    Duration repairAfterLanding() {
        return repairAfterLanding;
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
