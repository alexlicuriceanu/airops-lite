package ro.upb.pushback.airline;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

import ro.upb.pushback.common.Repository;
import ro.upb.pushback.fleet.Aircraft;
import ro.upb.pushback.network.Airport;
import ro.upb.pushback.network.Schedule;

/**
 * An airline with the airports it serves, its fleet and its schedule for one day.
 */
public final class Airline {

    private final String name;
    private final Repository<String, Airport> airports;
    private final Repository<String, Aircraft> fleet;
    private final Schedule schedule;

    public Airline(String name, Repository<String, Airport> airports, Repository<String, Aircraft> fleet,
                   Schedule schedule) {
        this.name = Objects.requireNonNull(name, "name");
        this.airports = Objects.requireNonNull(airports, "airports");
        this.fleet = Objects.requireNonNull(fleet, "fleet");
        this.schedule = Objects.requireNonNull(schedule, "schedule");
    }

    public String name() {
        return name;
    }

    /**
     * The airports served, as a read-only view.
     */
    public Collection<Airport> airports() {
        return airports.all();
    }

    public Optional<Airport> findAirport(String code) {
        return airports.find(code);
    }

    /**
     * The aircraft of the fleet, as a read-only view.
     */
    public Collection<Aircraft> fleet() {
        return fleet.all();
    }

    public Optional<Aircraft> findAircraft(String tailNumber) {
        return fleet.find(tailNumber);
    }

    public Schedule schedule() {
        return schedule;
    }
}
