package ro.upb.pushback.fleet;

import java.time.Duration;
import java.util.Objects;

import ro.upb.pushback.common.Identifiable;

/**
 * An aircraft of the fleet, identified by its tail number.
 * <p>
 * The size category decides how long the aircraft needs on the ground between two flights,
 * so each subclass supplies its own {@link #minimumTurnaround()}.
 */
public abstract sealed class Aircraft implements Identifiable<String> permits RegionalJet, NarrowBody, WideBody {

    private final String tailNumber;
    private final AircraftSpec spec;

    protected Aircraft(String tailNumber, AircraftSpec spec) {
        this.tailNumber = Objects.requireNonNull(tailNumber, "tailNumber");
        this.spec = Objects.requireNonNull(spec, "spec");
    }

    /**
     * The shortest time between landing and the next departure.
     */
    public abstract Duration minimumTurnaround();

    /**
     * Returns a new aircraft with the same configuration as this one and another tail number.
     */
    public abstract Aircraft copyAs(String newTailNumber);

    @Override
    public final String id() {
        return tailNumber;
    }

    public final String tailNumber() {
        return tailNumber;
    }

    public final AircraftSpec spec() {
        return spec;
    }

    @Override
    public final boolean equals(Object other) {
        return other instanceof Aircraft aircraft && tailNumber.equals(aircraft.tailNumber);
    }

    @Override
    public final int hashCode() {
        return tailNumber.hashCode();
    }

    @Override
    public final String toString() {
        return tailNumber + " (" + spec.typeCode() + ")";
    }
}
