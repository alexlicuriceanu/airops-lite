package airops.fleet;

import java.time.Duration;

/**
 * How often an aircraft needs its regular check: after a number of flight hours or of cycles, whichever comes first.
 */
public record MaintenanceProgram(Duration maxFlightTime, int maxCycles, Duration checkDuration) {

    /**
     * A check every 600 flight hours or 500 cycles that takes 10 hours. These are rounded, illustrative values.
     */
    public static final MaintenanceProgram STANDARD =
            new MaintenanceProgram(Duration.ofHours(600), 500, Duration.ofHours(10));

    boolean allows(AircraftUsage usage) {
        return usage.flightTime().compareTo(maxFlightTime) <= 0 && usage.cycles() <= maxCycles;
    }
}
