package ro.upb.pushback.network;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import ro.upb.pushback.common.DuplicateEntityException;
import ro.upb.pushback.common.Repository;
import ro.upb.pushback.common.SchedulingException;
import ro.upb.pushback.fleet.Aircraft;

/**
 * The flights of one day, grouped into one rotation per aircraft.
 * A schedule can only be created if every aircraft is able to fly its rotation.
 */
public final class Schedule {

    private final Repository<String, Flight> flights;
    private final Map<String, Rotation> rotationsByTailNumber;

    private Schedule(Repository<String, Flight> flights, Map<String, Rotation> rotationsByTailNumber) {
        this.flights = flights;
        this.rotationsByTailNumber = rotationsByTailNumber;
    }

    /**
     * @throws DuplicateEntityException if two flights have the same number
     * @throws SchedulingException      if an aircraft cannot fly the flights assigned to it
     */
    public static Schedule of(Collection<Flight> flights) throws DuplicateEntityException, SchedulingException {
        List<Flight> ordered = new ArrayList<>(flights);
        ordered.sort(Flight.BY_DEPARTURE);

        Repository<String, Flight> flightsByNumber = new Repository<>("flight");
        flightsByNumber.addAll(ordered);
        return new Schedule(flightsByNumber, buildRotations(ordered));
    }

    private static Map<String, Rotation> buildRotations(List<Flight> flights) throws SchedulingException {
        Map<String, List<Flight>> flightsByTailNumber = new TreeMap<>();
        for (Flight flight : flights) {
            flightsByTailNumber.computeIfAbsent(flight.aircraft().tailNumber(), tail -> new ArrayList<>()).add(flight);
        }

        Map<String, Rotation> rotations = new TreeMap<>();
        for (Map.Entry<String, List<Flight>> entry : flightsByTailNumber.entrySet()) {
            Aircraft aircraft = entry.getValue().get(0).aircraft();
            rotations.put(entry.getKey(), Rotation.of(aircraft, entry.getValue()));
        }
        return rotations;
    }

    /**
     * All flights in order of departure, as a read-only view.
     */
    public Collection<Flight> flights() {
        return flights.all();
    }

    public Optional<Flight> findFlight(String number) {
        return flights.find(number);
    }

    /**
     * All rotations in order of tail number, as a read-only view.
     */
    public Collection<Rotation> rotations() {
        return Collections.unmodifiableCollection(rotationsByTailNumber.values());
    }

    /**
     * The rotation of an aircraft, or empty if it does not fly that day.
     */
    public Optional<Rotation> findRotation(String tailNumber) {
        return Optional.ofNullable(rotationsByTailNumber.get(tailNumber));
    }
}
