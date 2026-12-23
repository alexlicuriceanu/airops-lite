package airops.recovery;

import airops.simulation.SimulationResult;

/**
 * One reason why a disrupted day costs money, measured in its own unit, such as minutes.
 */
@FunctionalInterface
public interface CostTerm {

    long measure(SimulationResult result);
}
