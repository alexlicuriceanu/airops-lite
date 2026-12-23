package airops.recovery;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import airops.fleet.Aircraft;
import airops.network.Flight;
import airops.simulation.OperationsPlan;

/**
 * Two aircraft fly each other's remaining flights.
 *
 * @param firstFlights  the remaining flights of the first aircraft, which the second one takes over
 * @param secondFlights the remaining flights of the second aircraft, which the first one takes over
 * @param readyFrom     when the aircraft can be ready for their new flights at the earliest
 */
public record SwapAircraft(Aircraft first, Aircraft second, List<Flight> firstFlights, List<Flight> secondFlights,
                           Instant readyFrom) implements RecoveryAction {

    public SwapAircraft {
        firstFlights = List.copyOf(firstFlights);
        secondFlights = List.copyOf(secondFlights);
    }

    @Override
    public Runnable applyTo(OperationsPlan plan) {
        Deque<Runnable> undo = new ArrayDeque<>();
        for (Flight flight : firstFlights) {
            undo.push(assign(plan, flight.number(), second));
        }
        for (Flight flight : secondFlights) {
            undo.push(assign(plan, flight.number(), first));
        }
        return () -> undo.forEach(Runnable::run);
    }

    private Runnable assign(OperationsPlan plan, String number, Aircraft aircraft) {
        Aircraft previousAircraft = plan.flight(number).aircraft();
        Optional<Instant> previousDeparture = plan.earliestDeparture(number);
        plan.assign(number, aircraft);
        plan.setEarliestDeparture(number, Optional.of(readyFrom));
        return () -> {
            plan.assign(number, previousAircraft);
            plan.setEarliestDeparture(number, previousDeparture);
        };
    }

    @Override
    public String toString() {
        return "swap %s (%s) with %s (%s)".formatted(first.tailNumber(), describe(firstFlights),
                second.tailNumber(), describe(secondFlights));
    }

    private static String describe(List<Flight> flights) {
        return flights.isEmpty() ? "no flights left" : "from " + flights.get(0).number();
    }
}
