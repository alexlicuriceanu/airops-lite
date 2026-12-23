package airops.network;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.Objects;

import airops.common.Identifiable;
import airops.fleet.Aircraft;

/**
 * A scheduled flight, identified by its number. Flights are immutable and created with {@link #builder(String)},
 * which chooses the subclass from the length of the route.
 */
public abstract sealed class Flight implements Identifiable<String> permits ShortHaul, MediumHaul, LongHaul {

    /**
     * Orders flights by scheduled departure, and by number when they leave at the same time.
     */
    public static final Comparator<Flight> BY_DEPARTURE =
            Comparator.comparing(Flight::scheduledDeparture).thenComparing(Flight::number);

    private final String number;
    private final Route route;
    private final ZonedDateTime scheduledDeparture;
    private final ZonedDateTime scheduledArrival;
    private final Aircraft aircraft;

    protected Flight(Builder builder) {
        this.number = builder.number;
        this.route = builder.route;
        this.scheduledDeparture = builder.scheduledDeparture;
        this.scheduledArrival = builder.scheduledArrival;
        this.aircraft = builder.aircraft;
    }

    public static Builder builder(String number) {
        return new Builder(number);
    }

    /**
     * The amount in euros that EU Regulation 261/2004 sets for a passenger on a route of this length.
     * Whether a passenger is owed anything is decided by the compensation policies.
     */
    public abstract int eu261AmountEuros();

    /**
     * The same amount for a flight that was operated, but arrived this late.
     */
    public int eu261AmountEuros(Duration arrivalDelay) {
        return eu261AmountEuros();
    }

    @Override
    public final String id() {
        return number;
    }

    public final String number() {
        return number;
    }

    public final Route route() {
        return route;
    }

    public final Airport origin() {
        return route.origin();
    }

    public final Airport destination() {
        return route.destination();
    }

    public final ZonedDateTime scheduledDeparture() {
        return scheduledDeparture;
    }

    public final ZonedDateTime scheduledArrival() {
        return scheduledArrival;
    }

    public final Aircraft aircraft() {
        return aircraft;
    }

    /**
     * The same flight, flown by another aircraft.
     */
    public final Flight flownBy(Aircraft otherAircraft) {
        return builder(number)
                .route(origin(), destination())
                .departingAt(scheduledDeparture)
                .arrivingAt(scheduledArrival)
                .operatedBy(otherAircraft)
                .build();
    }

    /**
     * The scheduled time from leaving one gate to reaching the other.
     */
    public final Duration blockTime() {
        return Duration.between(scheduledDeparture, scheduledArrival);
    }

    @Override
    public final boolean equals(Object other) {
        return other instanceof Flight flight && number.equals(flight.number);
    }

    @Override
    public final int hashCode() {
        return number.hashCode();
    }

    @Override
    public final String toString() {
        return number + " " + route;
    }

    /**
     * Collects the details of a flight and checks them once, in {@link #build()}.
     */
    public static final class Builder {

        private final String number;
        private Route route;
        private ZonedDateTime scheduledDeparture;
        private ZonedDateTime scheduledArrival;
        private Aircraft aircraft;

        private Builder(String number) {
            this.number = Objects.requireNonNull(number, "number");
        }

        public Builder route(Airport origin, Airport destination) {
            this.route = new Route(origin, destination);
            return this;
        }

        public Builder departingAt(ZonedDateTime departure) {
            this.scheduledDeparture = departure;
            return this;
        }

        public Builder arrivingAt(ZonedDateTime arrival) {
            this.scheduledArrival = arrival;
            return this;
        }

        public Builder operatedBy(Aircraft operatingAircraft) {
            this.aircraft = operatingAircraft;
            return this;
        }

        /**
         * @throws IllegalArgumentException if a detail is missing or the flight does not arrive after it departs
         */
        public Flight build() {
            requirePresent(route, "route");
            requirePresent(scheduledDeparture, "departure time");
            requirePresent(scheduledArrival, "arrival time");
            requirePresent(aircraft, "aircraft");
            if (!scheduledArrival.isAfter(scheduledDeparture)) {
                throw new IllegalArgumentException("Flight " + number + " must arrive after it departs");
            }

            double distanceKm = route.distanceKm();
            if (distanceKm <= ShortHaul.MAX_DISTANCE_KM) {
                return new ShortHaul(this);
            }
            if (distanceKm <= MediumHaul.MAX_DISTANCE_KM) {
                return new MediumHaul(this);
            }
            return new LongHaul(this);
        }

        private void requirePresent(Object value, String name) {
            if (value == null) {
                throw new IllegalArgumentException("Flight " + number + " has no " + name);
            }
        }
    }
}
