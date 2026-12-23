package airops.recovery;

import java.util.List;

import airops.simulation.SimulationResult;

/**
 * How the airline recovered from a scenario.
 *
 * @param decisions what it decided, in order of time
 * @param result    how the day went with these decisions
 */
public record Recovery(List<Decision> decisions, SimulationResult result) {

    public Recovery {
        decisions = List.copyOf(decisions);
    }
}
