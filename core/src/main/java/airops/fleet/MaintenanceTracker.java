package airops.fleet;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Counts the flight hours and cycles of each aircraft, and tells when its next check is needed.
 * An aircraft that was never recorded counts as just checked.
 */
public final class MaintenanceTracker {

    private final MaintenanceProgram program;
    private final Map<String, AircraftUsage> usageByTailNumber = new HashMap<>();

    public MaintenanceTracker(MaintenanceProgram program, Collection<AircraftUsage> usages) {
        this.program = program;
        for (AircraftUsage usage : usages) {
            usageByTailNumber.put(usage.aircraft().tailNumber(), usage);
        }
    }

    /**
     * Returns a tracker with the same values that can be changed without affecting this one.
     */
    public MaintenanceTracker copy() {
        return new MaintenanceTracker(program, usageByTailNumber.values());
    }

    /**
     * Whether a flight of this length would take the aircraft over a limit.
     */
    public boolean isCheckNeededBefore(Aircraft aircraft, Duration blockTime) {
        AircraftUsage usage = usageOf(aircraft);
        boolean justChecked = usage.cycles() == 0 && usage.flightTime().isZero();
        return !justChecked && !program.allows(usage.plusFlight(blockTime));
    }

    public void recordFlight(Aircraft aircraft, Duration blockTime) {
        usageByTailNumber.put(aircraft.tailNumber(), usageOf(aircraft).plusFlight(blockTime));
    }

    public void recordCheck(Aircraft aircraft) {
        usageByTailNumber.put(aircraft.tailNumber(), usageOf(aircraft).afterCheck());
    }

    public AircraftUsage usageOf(Aircraft aircraft) {
        return usageByTailNumber.getOrDefault(aircraft.tailNumber(), new AircraftUsage(aircraft, Duration.ZERO, 0));
    }

    public Duration checkDuration() {
        return program.checkDuration();
    }
}
