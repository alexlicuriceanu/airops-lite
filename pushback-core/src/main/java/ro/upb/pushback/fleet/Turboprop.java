package ro.upb.pushback.fleet;

import java.time.Duration;

/**
 * A propeller-driven aircraft for short regional routes, such as the ATR 72.
 */
public final class Turboprop extends Aircraft {

    private static final Duration MINIMUM_TURNAROUND = Duration.ofMinutes(30);

    public Turboprop(String tailNumber, AircraftSpec spec) {
        super(tailNumber, spec);
    }

    @Override
    public Duration minimumTurnaround() {
        return MINIMUM_TURNAROUND;
    }

    @Override
    public Turboprop copyAs(String newTailNumber) {
        return new Turboprop(newTailNumber, spec());
    }
}
