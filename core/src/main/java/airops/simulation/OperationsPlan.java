package airops.simulation;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import airops.crew.CrewMember;
import airops.crew.CrewPlan;
import airops.crew.Duty;
import airops.fleet.Aircraft;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.Rotation;
import airops.network.Schedule;

/**
 * What the airline intends to do today. It starts as the published schedule and changes while the airline recovers
 * from a disruption; the schedule itself, against which delays are measured, stays the same.
 */
public final class OperationsPlan {

    private final Schedule schedule;
    private final CrewPlan crewPlan;

    /** Every flight with the aircraft that flies it now, in order of scheduled departure. */
    private final Map<String, Flight> flights = new LinkedHashMap<>();
    private final Map<String, DelayCause> cancellations = new HashMap<>();
    private final Map<String, Instant> earliestDepartures = new HashMap<>();
    private List<Duty> duties;

    public OperationsPlan(Schedule schedule, CrewPlan crewPlan) {
        this.schedule = schedule;
        this.crewPlan = crewPlan;
        for (Flight flight : schedule.flights()) {
            flights.put(flight.number(), flight);
        }
        this.duties = List.copyOf(crewPlan.roster().duties());
    }

    /**
     * An independent copy, so that several changes can be tried out at the same time.
     */
    public OperationsPlan copy() {
        OperationsPlan copy = new OperationsPlan(schedule, crewPlan);
        copy.flights.putAll(flights);
        copy.cancellations.putAll(cancellations);
        copy.earliestDepartures.putAll(earliestDepartures);
        copy.duties = duties;
        return copy;
    }

    public Schedule schedule() {
        return schedule;
    }

    /**
     * The flight with the aircraft that flies it now.
     */
    public Flight flight(String number) {
        Flight flight = flights.get(number);
        if (flight == null) {
            throw new IllegalArgumentException("Unknown flight: " + number);
        }
        return flight;
    }

    /**
     * The flights that are not cancelled, in order of scheduled departure.
     */
    public List<Flight> flights() {
        List<Flight> active = new ArrayList<>(flights.values());
        active.removeIf(this::isCancelled);
        return active;
    }

    /**
     * The flights that each aircraft of the schedule flies now, in order of scheduled departure.
     */
    public Map<Aircraft, List<Flight>> flightsByAircraft() {
        Map<Aircraft, List<Flight>> flightsByAircraft = new LinkedHashMap<>();
        for (Rotation rotation : schedule.rotations()) {
            flightsByAircraft.put(rotation.aircraft(), new ArrayList<>());
        }
        for (Flight flight : flights()) {
            flightsByAircraft.get(flight.aircraft()).add(flight);
        }
        return flightsByAircraft;
    }

    public void assign(String number, Aircraft aircraft) {
        flights.put(number, flight(number).flownBy(aircraft));
    }

    public void cancel(String number, DelayCause cause) {
        cancellations.put(flight(number).number(), cause);
    }

    public void reinstate(String number) {
        cancellations.remove(number);
    }

    public boolean isCancelled(Flight flight) {
        return cancellations.containsKey(flight.number());
    }

    /**
     * Why a flight is cancelled, or empty if it is not.
     */
    public Optional<DelayCause> cancellationCause(Flight flight) {
        return Optional.ofNullable(cancellations.get(flight.number()));
    }

    /**
     * The time before which a flight must not leave, or empty if only its schedule counts.
     */
    public Optional<Instant> earliestDeparture(String number) {
        return Optional.ofNullable(earliestDepartures.get(number));
    }

    /**
     * @param time the new earliest departure, or empty to follow the schedule again
     */
    public void setEarliestDeparture(String number, Optional<Instant> time) {
        time.ifPresentOrElse(value -> earliestDepartures.put(number, value), () -> earliestDepartures.remove(number));
    }

    /**
     * The duties of the crew, without cancelled flights. Someone whose flights are all cancelled is left out.
     */
    public List<Duty> duties() {
        if (cancellations.isEmpty()) {
            return duties;
        }
        List<Duty> active = new ArrayList<>();
        for (Duty duty : duties) {
            List<Flight> remaining = new ArrayList<>(duty.flights());
            remaining.removeIf(this::isCancelled);
            if (!remaining.isEmpty()) {
                active.add(new Duty(duty.crewMember(), remaining, duty.reportTime()));
            }
        }
        return active;
    }

    /**
     * The duties of the crew, with the cancelled flights still in them.
     */
    public List<Duty> assignedDuties() {
        return duties;
    }

    public void assignDuties(Collection<Duty> newDuties) {
        duties = List.copyOf(newDuties);
    }

    /**
     * Those who were in reserve in the morning and have no duty yet.
     */
    public List<CrewMember> reserves() {
        List<CrewMember> reserves = new ArrayList<>(crewPlan.reserves());
        for (Duty duty : duties) {
            reserves.remove(duty.crewMember());
        }
        return reserves;
    }
}
