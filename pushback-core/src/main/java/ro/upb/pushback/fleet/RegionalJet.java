package ro.upb.pushback.fleet;

import java.time.Duration;

/**
 * A small jet for short routes, such as the Embraer E195.
 */
public final class RegionalJet extends Aircraft {

    private static final Duration MINIMUM_TURNAROUND = Duration.ofMinutes(30);

    public RegionalJet(String tailNumber, AircraftSpec spec) {
        super(tailNumber, spec);
    }

    @Override
    public Duration minimumTurnaround() {
        return MINIMUM_TURNAROUND;
    }

    @Override
    public RegionalJet copyAs(String newTailNumber) {
        return new RegionalJet(newTailNumber, spec());
    }
}
