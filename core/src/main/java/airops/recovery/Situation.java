package airops.recovery;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import airops.crew.CrewMember;
import airops.crew.Duty;
import airops.fleet.Aircraft;
import airops.network.Airport;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.simulation.OperationsPlan;
import airops.simulation.SimulationResult;

/**
 * What the airline knows when it has to decide: the plan so far, and a forecast of the day if nothing is changed.
 * Disruptions that are still to come are not known.
 */
public final class Situation {

    /** How long before its departure a flight can still be changed. */
    static final Duration NOTICE = Duration.ofMinutes(30);

    private final Instant now;
    private final OperationsPlan plan;
    private final SimulationResult forecast;
    private final Set<String> sickCrewIds;
    private final Map<String, FlightOutcome> forecastByFlight = new HashMap<>();

    /**
     * @param plan it must not be changed while strategies look at the situation
     */
    public Situation(Instant now, OperationsPlan plan, SimulationResult forecast, Set<String> sickCrewIds) {
        this.now = now;
        this.plan = plan;
        this.forecast = forecast;
        this.sickCrewIds = Set.copyOf(sickCrewIds);
        for (FlightOutcome outcome : forecast.day().outcomes()) {
            forecastByFlight.put(outcome.flight().number(), outcome);
        }
    }

    public SimulationResult forecast() {
        return forecast;
    }

    /**
     * When a change that is decided now can take effect at the earliest.
     */
    public Instant earliestChange() {
        return now.plus(NOTICE);
    }

    /**
     * When the flight is expected to leave, or empty if it is cancelled.
     */
    public Optional<Instant> expectedDeparture(Flight flight) {
        return forecastByFlight.get(flight.number()) instanceof OperatedFlight operated
                ? Optional.of(operated.actualDeparture().toInstant())
                : Optional.empty();
    }

    public Duration expectedDelay(Flight flight) {
        return expectedDeparture(flight)
                .map(departure -> Duration.between(flight.scheduledDeparture().toInstant(), departure))
                .orElse(Duration.ZERO);
    }

    /**
     * Why the flight is expected to be late, or empty if it is not.
     */
    public Optional<DelayCause> expectedCause(Flight flight) {
        return forecastByFlight.get(flight.number()).cause();
    }

    /**
     * Whether the flight leaves late enough for a change to be possible.
     */
    public boolean canChange(Flight flight) {
        return expectedDeparture(flight)
                .filter(departure -> !departure.isBefore(earliestChange()))
                .isPresent();
    }

    /**
     * The flights that are not cancelled, in order of scheduled departure.
     */
    public List<Flight> flights() {
        return plan.flights();
    }

    /**
     * The airport where the day begins.
     */
    public Airport base() {
        return plan.schedule().flights().iterator().next().origin();
    }

    /**
     * The flights of each aircraft, in the order in which it flies them.
     */
    public Map<Aircraft, List<Flight>> flightsByAircraft() {
        return plan.flightsByAircraft();
    }

    /**
     * The duties that are carried out as planned, by the id of the crew member. A duty that someone else has taken
     * over because of sickness is left out.
     */
    public Map<String, Duty> dutiesAsPlanned() {
        Map<String, Duty> duties = new LinkedHashMap<>();
        for (Duty duty : plan.duties()) {
            if (forecast.duties().contains(duty)) {
                duties.put(duty.crewMember().id(), duty);
            }
        }
        return duties;
    }

    /**
     * The crew members in reserve who are healthy and have not been called yet.
     */
    public List<CrewMember> availableReserves() {
        List<CrewMember> reserves = new ArrayList<>(plan.reserves());
        reserves.removeIf(reserve -> sickCrewIds.contains(reserve.id()));
        for (Duty duty : forecast.duties()) {
            reserves.remove(duty.crewMember());
        }
        return reserves;
    }
}
