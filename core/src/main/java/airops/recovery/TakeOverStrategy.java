package airops.recovery;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;

import airops.crew.CrewComplement;
import airops.crew.CrewMember;
import airops.crew.Duty;
import airops.crew.Pilot;
import airops.crew.ReserveFinder;
import airops.fleet.Aircraft;
import airops.network.Airport;
import airops.network.Flight;

/**
 * Lets another aircraft take over one or more round trips of a late one, if it is free between its own flights and
 * has the seats.
 * <p>
 * The crew stays with the flights. If the pilots are not trained for the other type, pilots in reserve take over.
 */
public final class TakeOverStrategy implements RecoveryStrategy {

    private static final Duration WORTH_A_CHANGE = Duration.ofMinutes(30);

    private final ToIntFunction<Flight> passengerCount;

    public TakeOverStrategy(ToIntFunction<Flight> passengerCount) {
        this.passengerCount = passengerCount;
    }

    @Override
    public List<RecoveryPlan> propose(Situation situation) {
        Map<Aircraft, List<Flight>> flightsByAircraft = situation.flightsByAircraft();
        List<RecoveryPlan> plans = new ArrayList<>();
        flightsByAircraft.forEach((late, flights) -> {
            for (List<Flight> trips : lateRoundTrips(flights, situation)) {
                flightsByAircraft.forEach((other, otherFlights) -> {
                    if (!other.equals(late) && isLargeEnough(other, late, trips)
                            && fitsBetween(otherFlights, trips, situation)) {
                        planFor(trips, late, other, situation).ifPresent(plans::add);
                    }
                });
            }
        });
        return plans;
    }

    /**
     * Finds every group of consecutive flights that starts and ends at the base and is late.
     */
    private static List<List<Flight>> lateRoundTrips(List<Flight> flights, Situation situation) {
        List<List<Flight>> groups = new ArrayList<>();
        for (int from = 0; from < flights.size(); from++) {
            Flight first = flights.get(from);
            if (first.origin().equals(situation.base()) && situation.canChange(first)) {
                for (int to = from + 1; to <= flights.size(); to++) {
                    List<Flight> group = flights.subList(from, to);
                    if (group.get(group.size() - 1).destination().equals(situation.base())
                            && isLate(group, situation)) {
                        groups.add(group);
                    }
                }
            }
        }
        return groups;
    }

    private static boolean isLate(List<Flight> flights, Situation situation) {
        for (Flight flight : flights) {
            if (situation.expectedDelay(flight).compareTo(WORTH_A_CHANGE) >= 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * The aircraft needs a seat for every passenger, and must not need more cabin crew than the flights have.
     */
    private boolean isLargeEnough(Aircraft other, Aircraft late, List<Flight> trips) {
        for (Flight flight : trips) {
            if (passengerCount.applyAsInt(flight) > other.spec().seats()) {
                return false;
            }
        }
        return CrewComplement.minimumFor(late).covers(CrewComplement.minimumFor(other));
    }

    /**
     * Whether the aircraft is at the right airport for each flight if it flies the trips in addition to its own, in
     * the order of the schedule.
     */
    private static boolean fitsBetween(List<Flight> ownFlights, List<Flight> trips, Situation situation) {
        List<Flight> all = new ArrayList<>(ownFlights);
        all.addAll(trips);
        all.sort(Flight.BY_DEPARTURE);

        Airport location = ownFlights.isEmpty() ? situation.base() : ownFlights.get(0).origin();
        boolean afterFirstTrip = false;
        for (Flight flight : all) {
            afterFirstTrip = afterFirstTrip || flight.equals(trips.get(0));
            if (!flight.origin().equals(location) || afterFirstTrip && !situation.canChange(flight)) {
                return false;
            }
            location = flight.destination();
        }
        return true;
    }

    private static Optional<RecoveryPlan> planFor(List<Flight> trips, Aircraft late, Aircraft other,
                                                  Situation situation) {
        List<RecoveryAction> actions = new ArrayList<>();
        actions.add(new MoveFlights(trips, late, other, situation.earliestChange()));

        List<CrewMember> reserves = situation.availableReserves();
        for (Duty duty : situation.forecast().duties()) {
            List<Flight> affected = affectedFlights(duty, trips, other);
            if (duty.crewMember() instanceof Pilot pilot && !affected.isEmpty() && !pilot.isQualifiedFor(other)) {
                Optional<Duty> replacement = replace(duty, affected, reserves, situation);
                if (replacement.isEmpty()) {
                    return Optional.empty();
                }
                reserves.remove(replacement.get().crewMember());
                actions.add(new AssignReserveCrew(pilot, replacement.get()));
            }
        }
        return Optional.of(new RecoveryPlan(actions));
    }

    private static List<Flight> affectedFlights(Duty duty, List<Flight> trips, Aircraft other) {
        List<Flight> affected = new ArrayList<>();
        for (Flight flight : trips) {
            if (duty.flights().contains(flight)) {
                affected.add(flight.flownBy(other));
            }
        }
        return affected;
    }

    /**
     * Finds a pilot for the other type. Someone who already stands in for a sick colleague cannot be replaced again.
     */
    private static Optional<Duty> replace(Duty duty, List<Flight> flights, List<CrewMember> reserves,
                                          Situation situation) {
        if (!duty.equals(situation.dutiesAsPlanned().get(duty.crewMember().id()))) {
            return Optional.empty();
        }
        Instant planned = flights.get(0).scheduledDeparture().toInstant().minus(Duty.REPORT_BEFORE_DEPARTURE);
        Instant earliest = situation.earliestChange();
        return ReserveFinder.find(reserves, duty.crewMember(), flights,
                planned.isAfter(earliest) ? planned : earliest);
    }
}
