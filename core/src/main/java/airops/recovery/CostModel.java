package airops.recovery;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

import airops.compensation.CompensationCalculator;
import airops.crew.Roster;
import airops.network.Flight;
import airops.simulation.SimulationResult;

/**
 * Puts a price on a day of operations, so that recovery plans can be compared. The cost is a sum of terms, each
 * with its own weight.
 */
public final class CostModel {

    /**
     * @param eurosPerUnit the weight: what one unit of the term costs
     */
    public record WeightedTerm(String name, double eurosPerUnit, CostTerm term) {
    }

    /**
     * An hour of a leisure passenger is worth about 20 euros, according to the EUROCONTROL Standard Inputs for
     * Economic Analyses, edition 10, chapter 42 (2022 prices).
     */
    private static final double EUROS_PER_PASSENGER_MINUTE = 20.0 / 60;

    /** Illustrative. High, because working beyond the limit is not a normal way to run an airline. */
    private static final double EUROS_PER_OVERTIME_MINUTE = 20;
    /** Illustrative: meals and calls, and a hotel for some. The airline owes them even if it owes no compensation. */
    private static final double EUROS_PER_CANCELLED_PASSENGER = 50;
    /** Illustrative. */
    private static final double EUROS_PER_RESERVE = 300;

    private final List<WeightedTerm> terms;

    public CostModel(List<WeightedTerm> terms) {
        this.terms = List.copyOf(terms);
    }

    /**
     * The model that the airline uses.
     */
    public static CostModel standard(CompensationCalculator compensation, ToIntFunction<Flight> passengers,
                                     Roster roster) {
        return new CostModel(List.of(
                new WeightedTerm("Passenger delay", EUROS_PER_PASSENGER_MINUTE,
                        CostTerms.passengerDelayMinutes(passengers)),
                new WeightedTerm("Compensation", 1, CostTerms.compensationEuros(compensation)),
                new WeightedTerm("Cancellations", 1, CostTerms::cancellationEuros),
                new WeightedTerm("Passenger care", EUROS_PER_CANCELLED_PASSENGER,
                        CostTerms.cancelledPassengers(passengers)),
                new WeightedTerm("Crew overtime", EUROS_PER_OVERTIME_MINUTE, CostTerms::crewOvertimeMinutes),
                new WeightedTerm("Reserve crew", EUROS_PER_RESERVE, CostTerms.reservesCalled(roster))));
    }

    public Cost costOf(SimulationResult result) {
        Map<String, Long> eurosByTerm = new LinkedHashMap<>();
        for (WeightedTerm weighted : terms) {
            long euros = Math.round(weighted.eurosPerUnit() * weighted.term().measure(result));
            eurosByTerm.merge(weighted.name(), euros, Long::sum);
        }
        return new Cost(eurosByTerm);
    }
}
