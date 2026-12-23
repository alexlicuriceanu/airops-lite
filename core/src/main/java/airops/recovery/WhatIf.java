package airops.recovery;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import airops.common.OperationsException;
import airops.simulation.OperationsPlan;
import airops.simulation.Scenario;
import airops.simulation.SimulationEngine;

/**
 * Finds out what recovery plans would cost: it applies each one to its own copy of the operations plan, simulates
 * the day and undoes the changes. A what-if must not be shared between threads.
 */
final class WhatIf {

    private final SimulationEngine simulation;
    private final CostModel costModel;
    private final Scenario scenario;
    private final OperationsPlan plan;
    private final Deque<Runnable> undoStack = new ArrayDeque<>();

    WhatIf(SimulationEngine simulation, CostModel costModel, Scenario scenario, OperationsPlan plan) {
        this.simulation = simulation;
        this.costModel = costModel;
        this.scenario = scenario;
        this.plan = plan.copy();
    }

    /**
     * @return the total cost in euros of each candidate, in the same order
     */
    List<Long> costsOf(List<RecoveryPlan> candidates) {
        List<Long> costs = new ArrayList<>();
        for (RecoveryPlan candidate : candidates) {
            costs.add(costOf(candidate));
        }
        return costs;
    }

    private long costOf(RecoveryPlan candidate) {
        try {
            for (RecoveryAction action : candidate.actions()) {
                undoStack.push(action.applyTo(plan));
            }
            return costModel.costOf(simulation.run(scenario, plan)).totalEuros();
        } catch (OperationsException e) {
            throw new IllegalStateException("Cannot simulate " + candidate, e);
        } finally {
            while (!undoStack.isEmpty()) {
                undoStack.pop().run();
            }
        }
    }
}
