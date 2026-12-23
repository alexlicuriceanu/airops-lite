package airops.app;

import java.io.PrintStream;
import java.util.List;
import java.util.Locale;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.compensation.CompensationCalculator;
import airops.compensation.Eu261Policy;
import airops.compensation.UsDotRefundPolicy;
import airops.crew.CrewPlan;
import airops.fleet.MaintenanceTracker;
import airops.network.Flight;
import airops.recovery.CostModel;
import airops.recovery.Decision;
import airops.recovery.ParallelScorer;
import airops.recovery.Recovery;
import airops.recovery.RecoveryAction;
import airops.recovery.RecoveryEngine;
import airops.simulation.EventBus;
import airops.simulation.Scenario;
import airops.simulation.SimulationEngine;
import airops.simulation.SimulationResult;

/**
 * Plays scenarios, without or with recovery, and prints what happened.
 */
final class ScenarioRunner implements AutoCloseable {

    /** Assumptions about passengers, until bookings are modelled. */
    private static final int AVERAGE_US_FARE_EUROS = 450;
    private static final int PERCENT_NOT_TRAVELLING_WHEN_VERY_LATE = 20;

    private static final String RULER = "=".repeat(80);

    private final PrintStream out;
    private final String city;
    private final EventLog log;
    private final SimulationEngine engine;
    private final ParallelScorer scorer;
    private final RecoveryEngine recoveryEngine;
    private final ResultTable table;

    ScenarioRunner(AirlineData data, PrintStream out) {
        this.out = out;
        Airline airline = data.airline();
        MaintenanceTracker maintenance = data.maintenance();
        CrewPlan crewPlan = data.crewPlan();

        // times are shown as at the airport where the day begins
        Flight firstFlight = airline.schedule().flights().iterator().next();
        this.city = firstFlight.origin().city();
        this.log = new EventLog(firstFlight.origin().zone(), firstFlight.scheduledDeparture().toLocalDate());
        this.engine = new SimulationEngine(airline.schedule(), maintenance, crewPlan, log.eventBus());

        PassengerEstimate passengers = new PassengerEstimate(airline.schedule());
        CompensationCalculator compensation = new CompensationCalculator(List.of(new Eu261Policy(),
                new UsDotRefundPolicy(AVERAGE_US_FARE_EUROS, PERCENT_NOT_TRAVELLING_WHEN_VERY_LATE)), passengers);
        CostModel costModel = CostModel.standard(compensation, passengers, crewPlan.roster());
        this.table = new ResultTable(compensation, costModel);

        SimulationEngine silent = new SimulationEngine(airline.schedule(), maintenance, crewPlan, new EventBus());
        this.scorer = new ParallelScorer(silent, costModel, Runtime.getRuntime().availableProcessors());
        this.recoveryEngine = new RecoveryEngine(silent, scorer, RecoveryEngine.allStrategies(passengers));
    }

    /**
     * Plays the scenario and accepts every delay.
     */
    void simulate(Scenario scenario) throws OperationsException {
        SimulationResult result = playWithoutRecovery(scenario);
        heading("Result");
        table.compare(List.of("Without recovery"), List.of(result)).forEach(out::println);
    }

    /**
     * Plays the scenario without and with recovery, and compares the results.
     *
     * @return how the day went with recovery
     */
    SimulationResult disrupt(Scenario scenario) throws OperationsException {
        SimulationResult withoutRecovery = playWithoutRecovery(scenario);
        Recovery recovery = recover(scenario);
        printDecisions(recovery);
        heading("Result");
        table.compare(List.of("Without recovery", "With recovery"), List.of(withoutRecovery, recovery.result()))
                .forEach(out::println);
        return recovery.result();
    }

    Recovery recover(Scenario scenario) throws OperationsException {
        return recoveryEngine.recover(scenario);
    }

    private SimulationResult playWithoutRecovery(Scenario scenario) throws OperationsException {
        SimulationResult result = engine.run(scenario);
        out.println();
        out.println(RULER);
        out.println("Scenario: " + scenario.name());
        out.println(RULER);

        heading("Disruption (" + city + " time)");
        List<String> entries = log.takeEntries();
        if (entries.isEmpty()) {
            out.println("  Nothing");
        }
        entries.forEach(out::println);
        return result;
    }

    private void printDecisions(Recovery recovery) {
        heading("Resolution (plans compared: %,d)", recovery.plansCompared());
        if (recovery.decisions().isEmpty()) {
            out.println("  Nothing: no change is worth it");
        }
        for (Decision decision : recovery.decisions()) {
            String time = log.time(decision.time());
            for (RecoveryAction action : decision.plan().actions()) {
                line("  %s  %s", time, action);
                time = " ".repeat(time.length());
            }
            line("         saves EUR %,d", decision.savedEuros());
        }
    }

    private void heading(String format, Object... values) {
        out.println();
        line(format, values);
    }

    private void line(String format, Object... values) {
        out.printf(Locale.ROOT, format + "%n", values);
    }

    /**
     * Stops the threads that compare recovery plans.
     */
    @Override
    public void close() {
        scorer.close();
    }
}
