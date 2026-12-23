package airops.network;

import java.util.Collection;

import airops.common.DuplicateEntityException;
import airops.common.EntityNotFoundException;
import airops.common.Repository;

/**
 * A finished day of operations, with exactly one outcome for each scheduled flight.
 */
public final class OperationsDay {

    private final Repository<String, FlightOutcome> outcomes;

    private OperationsDay(Repository<String, FlightOutcome> outcomes) {
        this.outcomes = outcomes;
    }

    /**
     * @throws DuplicateEntityException if a flight has two outcomes
     * @throws EntityNotFoundException  if a scheduled flight has no outcome
     */
    public static OperationsDay of(Schedule schedule, Collection<? extends FlightOutcome> outcomes)
            throws DuplicateEntityException, EntityNotFoundException {
        Repository<String, FlightOutcome> given = new Repository<>("outcome of flight");
        given.addAll(outcomes);

        Repository<String, FlightOutcome> inScheduleOrder = new Repository<>("outcome of flight");
        for (Flight flight : schedule.flights()) {
            inScheduleOrder.add(given.require(flight.number()));
        }
        return new OperationsDay(inScheduleOrder);
    }

    /**
     * The outcomes in order of scheduled departure, as a read-only view.
     */
    public Collection<FlightOutcome> outcomes() {
        return outcomes.all();
    }
}
