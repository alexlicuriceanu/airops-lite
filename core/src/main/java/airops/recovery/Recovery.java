package airops.recovery;

import java.util.List;

import airops.simulation.SimulationResult;

/**
 * How the airline recovered from a scenario.
 *
 * @param decisions     what it decided, in order of time
 * @param plansCompared how many plans it put a price on to get there
 * @param result        how the day went with these decisions
 */
public record Recovery(List<Decision> decisions, int plansCompared, SimulationResult result) {

    public Recovery {
        decisions = List.copyOf(decisions);
    }
}
