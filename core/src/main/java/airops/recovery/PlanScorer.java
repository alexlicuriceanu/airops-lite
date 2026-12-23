package airops.recovery;

import java.util.List;

import airops.simulation.OperationsPlan;
import airops.simulation.Scenario;

/**
 * Works out what several recovery plans would cost. Every implementation gives the same result.
 */
public interface PlanScorer {

    /**
     * @param plan the plan of the day so far; it is not changed
     * @return the total cost in euros of each candidate, in the same order
     */
    List<Long> score(OperationsPlan plan, Scenario scenario, List<RecoveryPlan> candidates);
}
