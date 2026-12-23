package airops.crew;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import airops.network.Flight;

/**
 * The flights one crew member works on in one day, in order of departure.
 *
 * @param reportTime when the crew member starts to work
 */
public record Duty(CrewMember crewMember, List<Flight> flights, Instant reportTime) {

    /** How long before the first departure the crew starts to prepare the flight. */
    public static final Duration REPORT_BEFORE_DEPARTURE = Duration.ofHours(1);

    public Duty {
        flights = inOrder(flights);
        Objects.requireNonNull(reportTime, "reportTime");
    }

    /**
     * A duty that starts one hour before the first departure.
     */
    public Duty(CrewMember crewMember, List<Flight> flights) {
        this(crewMember, flights,
                inOrder(flights).get(0).scheduledDeparture().toInstant().minus(REPORT_BEFORE_DEPARTURE));
    }

    private static List<Flight> inOrder(List<Flight> flights) {
        if (flights.isEmpty()) {
            throw new IllegalArgumentException("A duty needs at least one flight");
        }
        List<Flight> ordered = new ArrayList<>(flights);
        ordered.sort(Flight.BY_DEPARTURE);
        return List.copyOf(ordered);
    }

    public Flight firstFlight() {
        return flights.get(0);
    }

    public Flight lastFlight() {
        return flights.get(flights.size() - 1);
    }

    /**
     * The planned flight duty period: from reporting until the last flight reaches the gate.
     */
    public Duration plannedLength() {
        return Duration.between(reportTime, lastFlight().scheduledArrival().toInstant());
    }

    /**
     * The longest flight duty period the rules allow for this duty.
     */
    public Duration maximumLength() {
        return DutyLimits.maximumFlightDutyPeriod(
                reportTime.atZone(crewMember.profile().homeBase().zone()).toLocalTime(), flights.size());
    }
}
