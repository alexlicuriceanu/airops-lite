package airops.simulation;

import java.util.Objects;

import airops.common.OperationsException;
import airops.crew.CrewPlan;
import airops.fleet.MaintenanceTracker;
import airops.network.Schedule;

/**
 * Plays a day of operations event by event and records how each flight went.
 * <p>
 * Sick crew members are replaced, but no other decisions are taken: the engine follows the given plan, and every
 * flight waits until it can leave. The same scenario and plan always give the same result.
 */
public final class SimulationEngine {

    private final Schedule schedule;
    private final MaintenanceTracker maintenance;
    private final CrewPlan crewPlan;
    private final EventBus eventBus;

    /**
     * @param maintenance the state of the fleet at the start of the day; it is not changed by the simulation
     */
    public SimulationEngine(Schedule schedule, MaintenanceTracker maintenance, CrewPlan crewPlan, EventBus eventBus) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.maintenance = Objects.requireNonNull(maintenance, "maintenance");
        this.crewPlan = Objects.requireNonNull(crewPlan, "crewPlan");
        this.eventBus = Objects.requireNonNull(eventBus, "eventBus");
    }

    /**
     * The plan of a day without disruptions: every flight as scheduled, with its own aircraft and crew.
     */
    public OperationsPlan originalPlan() {
        return new OperationsPlan(schedule, crewPlan);
    }

    public SimulationResult run(Scenario scenario) throws OperationsException {
        return run(scenario, originalPlan());
    }

    /**
     * Plays the scenario for a changed plan. The plan itself is not changed.
     */
    public SimulationResult run(Scenario scenario, OperationsPlan plan) throws OperationsException {
        return new SimulationRun(plan, maintenance.copy(), eventBus).play(scenario);
    }
}
