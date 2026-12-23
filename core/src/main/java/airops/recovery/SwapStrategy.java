package airops.recovery;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import airops.fleet.Aircraft;
import airops.network.Airport;
import airops.network.Flight;

/**
 * Lets a late aircraft change places with another one of the same type, at the airport where both start their day.
 * The type must be the same because the pilots stay with their flights and are trained for one type.
 */
public final class SwapStrategy implements RecoveryStrategy {

    private static final Duration WORTH_A_SWAP = Duration.ofMinutes(30);

    /** The point at which an aircraft can leave its rotation: after the flights done, before the remaining ones. */
    private record SwapPoint(List<Flight> done, List<Flight> remaining) {
    }

    @Override
    public List<RecoveryPlan> propose(Situation situation) {
        List<Map.Entry<Aircraft, List<Flight>>> rotations = new ArrayList<>(situation.flightsByAircraft().entrySet());
        List<RecoveryPlan> plans = new ArrayList<>();
        for (int i = 0; i < rotations.size(); i++) {
            for (int j = i + 1; j < rotations.size(); j++) {
                Aircraft first = rotations.get(i).getKey();
                Aircraft second = rotations.get(j).getKey();
                List<Flight> firstFlights = rotations.get(i).getValue();
                List<Flight> secondFlights = rotations.get(j).getValue();
                if (isSameType(first, second)
                        && (isLate(firstFlights, situation) || isLate(secondFlights, situation))) {
                    addSwaps(first, firstFlights, second, secondFlights, situation, plans);
                }
            }
        }
        return plans;
    }

    private static boolean isSameType(Aircraft first, Aircraft second) {
        return first.spec().typeCode().equals(second.spec().typeCode());
    }

    private static boolean isLate(List<Flight> flights, Situation situation) {
        for (Flight flight : flights) {
            if (situation.canChange(flight) && situation.expectedDelay(flight).compareTo(WORTH_A_SWAP) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static void addSwaps(Aircraft first, List<Flight> firstFlights, Aircraft second,
                                 List<Flight> secondFlights, Situation situation, List<RecoveryPlan> plans) {
        for (SwapPoint ofFirst : swapPoints(firstFlights, situation)) {
            for (SwapPoint ofSecond : swapPoints(secondFlights, situation)) {
                boolean changesSomething = !ofFirst.remaining().isEmpty() || !ofSecond.remaining().isEmpty();
                if (changesSomething && canFollow(ofFirst.done(), ofSecond.remaining())
                        && canFollow(ofSecond.done(), ofFirst.remaining())) {
                    plans.add(new RecoveryPlan(List.of(new SwapAircraft(first, second, ofFirst.remaining(),
                            ofSecond.remaining(), situation.earliestChange()))));
                }
            }
        }
    }

    /**
     * Finds every moment from now on at which the aircraft is at its base, the end of the day included.
     */
    private static List<SwapPoint> swapPoints(List<Flight> flights, Situation situation) {
        List<SwapPoint> points = new ArrayList<>();
        if (flights.isEmpty()) {
            return points;
        }
        Airport base = flights.get(0).origin();
        for (int i = 0; i < flights.size(); i++) {
            if (flights.get(i).origin().equals(base) && situation.canChange(flights.get(i))) {
                points.add(new SwapPoint(flights.subList(0, i), flights.subList(i, flights.size())));
            }
        }
        if (flights.get(flights.size() - 1).destination().equals(base)) {
            points.add(new SwapPoint(flights, List.of()));
        }
        return points;
    }

    /**
     * An aircraft flies in the order of the schedule, so it cannot take over flights from before its last one.
     */
    private static boolean canFollow(List<Flight> done, List<Flight> remaining) {
        return done.isEmpty() || remaining.isEmpty()
                || Flight.BY_DEPARTURE.compare(done.get(done.size() - 1), remaining.get(0)) < 0;
    }
}
