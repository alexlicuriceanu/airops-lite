package airops.recovery;

import java.util.List;

import airops.simulation.OperationsPlan;
import airops.simulation.Scenario;
import airops.simulation.SimulationEngine;

/**
 * Scores one plan after another.
 */
public final class SequentialScorer implements PlanScorer {

    private final SimulationEngine simulation;
    private final CostModel costModel;

    public SequentialScorer(SimulationEngine simulation, CostModel costModel) {
        this.simulation = simulation;
        this.costModel = costModel;
    }

    @Override
    public List<Long> score(OperationsPlan plan, Scenario scenario, List<RecoveryPlan> candidates) {
        return new WhatIf(simulation, costModel, scenario, plan).costsOf(candidates);
    }
}
