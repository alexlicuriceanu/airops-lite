package airops.fleet;

import java.time.Duration;

/**
 * How much an aircraft has flown since its last maintenance check.
 *
 * @param cycles the number of flights, each counting as one takeoff and one landing
 */
public record AircraftUsage(Aircraft aircraft, Duration flightTime, int cycles) {

    public AircraftUsage {
        if (flightTime.isNegative() || cycles < 0) {
            throw new IllegalArgumentException("The usage of " + aircraft + " cannot be negative");
        }
    }

    public AircraftUsage plusFlight(Duration blockTime) {
        return new AircraftUsage(aircraft, flightTime.plus(blockTime), cycles + 1);
    }

    public AircraftUsage afterCheck() {
        return new AircraftUsage(aircraft, Duration.ZERO, 0);
    }
}
