package airops.recovery;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import airops.simulation.OperationsPlan;
import airops.simulation.Scenario;
import airops.simulation.SimulationEngine;

/**
 * Divides the plans over several threads. Each thread works on its own copy of the operations plan, so they do not
 * share anything that changes.
 */
public final class ParallelScorer implements PlanScorer, AutoCloseable {

    private final SimulationEngine simulation;
    private final CostModel costModel;
    private final int threads;
    private final ExecutorService executor;

    /**
     * @param simulation an engine whose event bus has no listeners, because they would be called by several threads
     */
    public ParallelScorer(SimulationEngine simulation, CostModel costModel, int threads) {
        this.simulation = simulation;
        this.costModel = costModel;
        this.threads = threads;
        this.executor = Executors.newFixedThreadPool(threads);
    }

    @Override
    public List<Long> score(OperationsPlan plan, Scenario scenario, List<RecoveryPlan> candidates) {
        int partSize = Math.max(1, Math.ceilDiv(candidates.size(), threads));
        List<CompletableFuture<List<Long>>> parts = new ArrayList<>();
        for (int from = 0; from < candidates.size(); from += partSize) {
            List<RecoveryPlan> part = candidates.subList(from, Math.min(from + partSize, candidates.size()));
            WhatIf whatIf = new WhatIf(simulation, costModel, scenario, plan);
            parts.add(CompletableFuture.supplyAsync(() -> whatIf.costsOf(part), executor));
        }

        List<Long> costs = new ArrayList<>();
        for (CompletableFuture<List<Long>> part : parts) {
            costs.addAll(part.join());
        }
        return costs;
    }

    /**
     * Waits for running work to finish and stops the threads.
     */
    @Override
    public void close() {
        executor.close();
    }
}
