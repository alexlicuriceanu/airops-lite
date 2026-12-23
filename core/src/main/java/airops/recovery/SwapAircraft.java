package airops.recovery;

import java.time.Instant;
import java.util.List;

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
        Runnable undoFirst = new MoveFlights(firstFlights, first, second, readyFrom).applyTo(plan);
        Runnable undoSecond = new MoveFlights(secondFlights, second, first, readyFrom).applyTo(plan);
        return () -> {
            undoSecond.run();
            undoFirst.run();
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
