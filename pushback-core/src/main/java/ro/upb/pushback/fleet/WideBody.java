package ro.upb.pushback.fleet;

import java.time.Duration;

/**
 * A twin-aisle aircraft for long routes, such as the Boeing 787.
 */
public final class WideBody extends Aircraft {

    private static final Duration MINIMUM_TURNAROUND = Duration.ofMinutes(90);

    public WideBody(String tailNumber, AircraftSpec spec) {
        super(tailNumber, spec);
    }

    @Override
    public Duration minimumTurnaround() {
        return MINIMUM_TURNAROUND;
    }

    @Override
    public WideBody copyAs(String newTailNumber) {
        return new WideBody(newTailNumber, spec());
    }
}
