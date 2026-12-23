package ro.upb.pushback.network;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import ro.upb.pushback.common.DisconnectedRotationException;
import ro.upb.pushback.common.SchedulingException;
import ro.upb.pushback.common.TurnaroundTooShortException;
import ro.upb.pushback.fleet.Aircraft;

/**
 * The chain of flights that one aircraft flies in a day, in order of departure.
 * A rotation can only be created if the aircraft is able to fly it.
 */
public final class Rotation {

    private final Aircraft aircraft;
    private final List<Flight> flights;

    private Rotation(Aircraft aircraft, List<Flight> flights) {
        this.aircraft = aircraft;
        this.flights = List.copyOf(flights);
    }

    /**
     * Orders the flights by departure and checks that the aircraft can fly them one after another.
     *
     * @throws SchedulingException      if a flight leaves from the wrong airport or too soon after the previous one
     * @throws IllegalArgumentException if there are no flights, or one is assigned to another aircraft
     */
    public static Rotation of(Aircraft aircraft, Collection<Flight> flights) throws SchedulingException {
        if (flights.isEmpty()) {
            throw new IllegalArgumentException("A rotation needs at least one flight");
        }
        List<Flight> ordered = new ArrayList<>(flights);
        ordered.sort(Flight.BY_DEPARTURE);

        Flight previous = null;
        for (Flight flight : ordered) {
            if (!flight.aircraft().equals(aircraft)) {
                throw new IllegalArgumentException("Flight " + flight + " is not assigned to " + aircraft);
            }
            if (previous != null) {
                checkConnection(previous, flight);
            }
            previous = flight;
        }
        return new Rotation(aircraft, ordered);
    }

    private static void checkConnection(Flight previous, Flight next) throws SchedulingException {
        Aircraft aircraft = next.aircraft();
        if (!previous.destination().equals(next.origin())) {
            throw new DisconnectedRotationException(aircraft.tailNumber(), next.number(),
                    previous.destination().code(), next.origin().code());
        }
        Duration groundTime = Duration.between(previous.scheduledArrival(), next.scheduledDeparture());
        if (groundTime.compareTo(aircraft.minimumTurnaround()) < 0) {
            throw new TurnaroundTooShortException(aircraft.tailNumber(), next.number(),
                    groundTime, aircraft.minimumTurnaround());
        }
    }

    public Aircraft aircraft() {
        return aircraft;
    }

    /**
     * The flights in order of departure, as a read-only list.
     */
    public List<Flight> flights() {
        return flights;
    }

    /**
     * The airports visited, such as "OTP-CLJ-OTP".
     */
    public String path() {
        return flights.get(0).origin() + flights.stream()
                .map(flight -> "-" + flight.destination())
                .collect(Collectors.joining());
    }

    @Override
    public String toString() {
        return aircraft + " " + path();
    }
}
