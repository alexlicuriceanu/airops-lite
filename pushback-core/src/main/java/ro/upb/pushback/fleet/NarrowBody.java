package ro.upb.pushback.fleet;

import java.time.Duration;

/**
 * A single-aisle aircraft for short and medium routes, such as the Airbus A320.
 */
public final class NarrowBody extends Aircraft {

    private static final Duration MINIMUM_TURNAROUND = Duration.ofMinutes(40);

    public NarrowBody(String tailNumber, AircraftSpec spec) {
        super(tailNumber, spec);
    }

    @Override
    public Duration minimumTurnaround() {
        return MINIMUM_TURNAROUND;
    }

    @Override
    public NarrowBody copyAs(String newTailNumber) {
        return new NarrowBody(newTailNumber, spec());
    }
}
