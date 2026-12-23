package airops.simulation;

import java.util.List;

import airops.crew.Duty;
import airops.network.OperationsDay;

/**
 * How a simulated day went.
 *
 * @param duties who really worked on which flights, after the replacement of sick crew members; someone called in on
 *               a day off is not known by name, so their duty is not listed
 */
public record SimulationResult(OperationsDay day, List<Duty> duties) {

    public SimulationResult {
        duties = List.copyOf(duties);
    }
}
