package airops.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.ATR72;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

class MaintenanceTrackerTest {

    private static final Duration HOUR = Duration.ofHours(1);
    private static final MaintenanceProgram PROGRAM = new MaintenanceProgram(Duration.ofHours(10), 5, Duration.ofHours(8));

    @Test
    void aFlightMayUseTheLastHourAndTheLastCycle() {
        assertFalse(trackerWith(Duration.ofHours(9), 1).isCheckNeededBefore(ATR72, HOUR));
        assertTrue(trackerWith(Duration.ofHours(9), 1).isCheckNeededBefore(ATR72, HOUR.plusMinutes(1)));
        assertFalse(trackerWith(HOUR, 4).isCheckNeededBefore(ATR72, HOUR));
        assertTrue(trackerWith(HOUR, 5).isCheckNeededBefore(ATR72, HOUR));
    }

    @Test
    void flightsAddUpUntilTheCheck() {
        MaintenanceTracker tracker = trackerWith(Duration.ofHours(8), 1);

        tracker.recordFlight(ATR72, HOUR);
        tracker.recordFlight(ATR72, HOUR);
        assertEquals(new AircraftUsage(ATR72, Duration.ofHours(10), 3), tracker.usageOf(ATR72));
        assertTrue(tracker.isCheckNeededBefore(ATR72, HOUR));

        tracker.recordCheck(ATR72);
        assertEquals(new AircraftUsage(ATR72, Duration.ZERO, 0), tracker.usageOf(ATR72));
        assertFalse(tracker.isCheckNeededBefore(ATR72, HOUR));
    }

    @Test
    void anUnknownAircraftCountsAsJustChecked() {
        assertFalse(trackerWith(HOUR, 1).isCheckNeededBefore(A320, HOUR));
    }

    @Test
    void anAircraftFreshFromItsCheckCanAlwaysFly() {
        // otherwise a flight longer than the limit would need one check after another
        assertFalse(trackerWith(Duration.ZERO, 0).isCheckNeededBefore(ATR72, Duration.ofHours(11)));
    }

    @Test
    void aCopyIsIndependent() {
        MaintenanceTracker original = trackerWith(HOUR, 1);

        original.copy().recordFlight(ATR72, HOUR);

        assertEquals(1, original.usageOf(ATR72).cycles());
    }

    @Test
    void usageCannotBeNegative() {
        assertThrows(IllegalArgumentException.class, () -> new AircraftUsage(ATR72, HOUR.negated(), 0));
        assertThrows(IllegalArgumentException.class, () -> new AircraftUsage(ATR72, HOUR, -1));
    }

    private static MaintenanceTracker trackerWith(Duration flightTime, int cycles) {
        return new MaintenanceTracker(PROGRAM, List.of(new AircraftUsage(ATR72, flightTime, cycles)));
    }
}
