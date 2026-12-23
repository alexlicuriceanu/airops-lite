package airops.recovery;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import airops.common.OperationsException;
import airops.network.Flight;
import airops.simulation.CrewSickness;
import airops.simulation.Disruption;
import airops.simulation.OperationsPlan;
import airops.simulation.Scenario;
import airops.simulation.SimulationEngine;
import airops.simulation.SimulationResult;

/**
 * Decides how to recover from disruptions. Each time something goes wrong, it asks the strategies for plans and
 * carries out the one that makes the day cheapest. It repeats this until no plan helps any more, so that several
 * strategies can be combined.
 * <p>
 * The engine only looks at disruptions that have already happened. That is why a decision can turn out badly.
 */
public final class RecoveryEngine {

    /** Changing the plan is work and annoys people, so it must be worth it. */
    private static final long MINIMUM_SAVING_EUROS = 1_000;

    private final SimulationEngine simulation;
    private final PlanScorer scorer;
    private final List<RecoveryStrategy> strategies;

    public RecoveryEngine(SimulationEngine simulation, PlanScorer scorer, List<RecoveryStrategy> strategies) {
        this.simulation = simulation;
        this.scorer = scorer;
        this.strategies = List.copyOf(strategies);
    }

    /**
     * Every strategy that the airline knows.
     */
    public static List<RecoveryStrategy> allStrategies() {
        return List.of(new SwapStrategy(), new CancelRoundTripStrategy(), new ReserveCrewStrategy(),
                new AnnounceDelaysStrategy());
    }

    public Recovery recover(Scenario scenario) throws OperationsException {
        List<Disruption> disruptions = new ArrayList<>(scenario.disruptions());
        disruptions.sort(Comparator.comparing(Disruption::time));

        OperationsPlan plan = simulation.originalPlan();
        List<Decision> decisions = new ArrayList<>();
        for (int known = 1; known <= disruptions.size(); known++) {
            Instant now = disruptions.get(known - 1).time();
            boolean moreAtTheSameTime = known < disruptions.size() && disruptions.get(known).time().equals(now);
            if (!moreAtTheSameTime) {
                Scenario soFar = new Scenario(scenario.name(), disruptions.subList(0, known));
                decisions.addAll(decide(now, soFar, plan));
            }
        }
        return new Recovery(decisions, simulation.run(scenario, plan));
    }

    /**
     * Applies the best plans to the operations plan, one after another.
     */
    private List<Decision> decide(Instant now, Scenario soFar, OperationsPlan plan) throws OperationsException {
        keepThePast(now, plan, simulation.run(soFar, plan));

        List<Decision> decisions = new ArrayList<>();
        Optional<Decision> best = findBest(now, soFar, plan);
        while (best.isPresent()) {
            for (RecoveryAction action : best.get().plan().actions()) {
                action.applyTo(plan);
            }
            decisions.add(best.get());
            best = findBest(now, soFar, plan);
        }
        return decisions;
    }

    /**
     * A flight that is still at the gate cannot leave in the past, whatever is decided now.
     */
    private static void keepThePast(Instant now, OperationsPlan plan, SimulationResult forecast) {
        Situation situation = new Situation(now, plan, forecast, Set.of());
        for (Flight flight : plan.flights()) {
            boolean atTheGate = situation.expectedDeparture(flight).filter(time -> !time.isBefore(now)).isPresent();
            boolean heldForLonger = plan.earliestDeparture(flight.number()).filter(now::isBefore).isPresent();
            if (atTheGate && !heldForLonger) {
                plan.setEarliestDeparture(flight.number(), Optional.of(now));
            }
        }
    }

    private Optional<Decision> findBest(Instant now, Scenario soFar, OperationsPlan plan) throws OperationsException {
        Situation situation = new Situation(now, plan, simulation.run(soFar, plan), sickCrewIds(soFar));
        List<RecoveryPlan> candidates = new ArrayList<>();
        candidates.add(RecoveryPlan.ACCEPT_THE_DELAY);
        for (RecoveryStrategy strategy : strategies) {
            candidates.addAll(strategy.propose(situation));
        }

        List<Long> costs = scorer.score(plan, soFar, candidates);
        int best = 0;
        for (int i = 1; i < costs.size(); i++) {
            if (costs.get(i) < costs.get(best)) {
                best = i;
            }
        }
        long saving = costs.get(0) - costs.get(best);
        return saving >= MINIMUM_SAVING_EUROS
                ? Optional.of(new Decision(now, candidates.get(best), saving))
                : Optional.empty();
    }

    private static Set<String> sickCrewIds(Scenario scenario) {
        Set<String> ids = new HashSet<>();
        for (Disruption disruption : scenario.disruptions()) {
            if (disruption instanceof CrewSickness sickness) {
                ids.add(sickness.crewId());
            }
        }
        return ids;
    }
}
