package airops.recovery;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

import airops.fleet.Aircraft;
import airops.network.Flight;
import airops.simulation.OperationsPlan;

/**
 * Another aircraft takes over some flights.
 *
 * @param readyFrom when the aircraft can be ready for its new flights at the earliest
 */
public record MoveFlights(List<Flight> flights, Aircraft from, Aircraft to, Instant readyFrom)
        implements RecoveryAction {

    public MoveFlights {
        flights = List.copyOf(flights);
    }

    @Override
    public Runnable applyTo(OperationsPlan plan) {
        Deque<Runnable> undo = new ArrayDeque<>();
        for (Flight flight : flights) {
            undo.push(move(flight.number(), plan));
        }
        return () -> undo.forEach(Runnable::run);
    }

    private Runnable move(String number, OperationsPlan plan) {
        Aircraft previousAircraft = plan.flight(number).aircraft();
        Optional<Instant> previousDeparture = plan.earliestDeparture(number);
        plan.assign(number, to);
        plan.setEarliestDeparture(number, Optional.of(readyFrom));
        return () -> {
            plan.assign(number, previousAircraft);
            plan.setEarliestDeparture(number, previousDeparture);
        };
    }

    @Override
    public String toString() {
        StringJoiner names = new StringJoiner(", ");
        flights.forEach(flight -> names.add(flight.toString()));
        return "%s takes over %s from %s".formatted(to.tailNumber(), names, from.tailNumber());
    }
}
