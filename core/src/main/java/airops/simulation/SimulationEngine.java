package airops.simulation;

import java.util.Objects;

import airops.common.OperationsException;
import airops.fleet.MaintenanceTracker;
import airops.network.OperationsDay;
import airops.network.Schedule;

/**
 * Plays a day of operations event by event and records how each flight went.
 * <p>
 * Nothing is done to recover from a disruption: every flight waits until it can leave. The same scenario always
 * gives the same result.
 */
public final class SimulationEngine {

    private final Schedule schedule;
    private final MaintenanceTracker maintenance;
    private final EventBus eventBus;

    /**
     * @param maintenance the state of the fleet at the start of the day; it is not changed by the simulation
     */
    public SimulationEngine(Schedule schedule, MaintenanceTracker maintenance, EventBus eventBus) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.maintenance = Objects.requireNonNull(maintenance, "maintenance");
        this.eventBus = Objects.requireNonNull(eventBus, "eventBus");
    }

    public OperationsDay run(Scenario scenario) throws OperationsException {
        return new SimulationRun(schedule, maintenance.copy(), eventBus).play(scenario);
    }
}
