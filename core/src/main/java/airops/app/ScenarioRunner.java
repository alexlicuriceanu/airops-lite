package airops.app;

import java.io.PrintStream;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.concurrent.atomic.AtomicInteger;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.compensation.CompensationCalculator;
import airops.compensation.Eu261Policy;
import airops.compensation.UsDotRefundPolicy;
import airops.crew.CrewMember;
import airops.crew.CrewPlan;
import airops.fleet.MaintenanceTracker;
import airops.network.DelayCause;
import airops.network.OperationsDay;
import airops.notification.DisruptionNotices;
import airops.notification.Notification;
import airops.notification.NotificationService;
import airops.recovery.Cost;
import airops.recovery.CostModel;
import airops.recovery.Decision;
import airops.recovery.ParallelScorer;
import airops.recovery.Recovery;
import airops.recovery.RecoveryEngine;
import airops.report.CompensationReport;
import airops.report.CrewReport;
import airops.report.CrewReportPrinter;
import airops.report.OpsReport;
import airops.simulation.AirportClosure;
import airops.simulation.EventBus;
import airops.simulation.FlightDelay;
import airops.simulation.MaintenanceStarted;
import airops.simulation.ReserveCalled;
import airops.simulation.Scenario;
import airops.simulation.SimulationEngine;
import airops.simulation.SimulationResult;
import airops.simulation.TechnicalFault;

/**
 * Plays scenarios, without or with recovery, and prints a short summary of each.
 */
final class ScenarioRunner implements AutoCloseable {

    /** Assumptions about passengers, until bookings are modelled. */
    private static final int AVERAGE_US_FARE_EUROS = 450;
    private static final int PERCENT_NOT_TRAVELLING_WHEN_VERY_LATE = 20;

    private static final int NOTIFICATION_WORKERS = 4;
    private static final int EXAMPLES_TO_PRINT = 2;

    private final PrintStream out;
    private final SimulationEngine engine;
    private final ZoneId localZone;
    private final CostModel costModel;
    private final ParallelScorer scorer;
    private final RecoveryEngine recoveryEngine;
    private final CompensationCalculator compensation;
    private final DisruptionNotices notices;

    ScenarioRunner(AirlineData data, PrintStream out) {
        Airline airline = data.airline();
        MaintenanceTracker maintenance = data.maintenance();
        CrewPlan crewPlan = data.crewPlan();
        this.out = out;
        this.localZone = airline.schedule().flights().iterator().next().origin().zone();
        this.engine = new SimulationEngine(airline.schedule(), maintenance, crewPlan, printingEventBus());

        PassengerEstimate passengers = new PassengerEstimate(airline.schedule());
        this.compensation = new CompensationCalculator(List.of(new Eu261Policy(),
                new UsDotRefundPolicy(AVERAGE_US_FARE_EUROS, PERCENT_NOT_TRAVELLING_WHEN_VERY_LATE)), passengers);
        this.notices = new DisruptionNotices(passengers);
        this.costModel = CostModel.standard(compensation, passengers, crewPlan.roster());

        SimulationEngine silent = new SimulationEngine(airline.schedule(), maintenance, crewPlan, new EventBus());
        this.scorer = new ParallelScorer(silent, costModel, Runtime.getRuntime().availableProcessors());
        this.recoveryEngine = new RecoveryEngine(silent, scorer, RecoveryEngine.allStrategies());
    }

    private EventBus printingEventBus() {
        EventBus bus = new EventBus();
        bus.subscribe(AirportClosure.class, closure -> line("  ! %s closed for %d min (%s)",
                closure.airportCode(), closure.duration().toMinutes(), label(closure.cause())));
        bus.subscribe(TechnicalFault.class, fault -> line("  ! %s needs a repair of %d min",
                fault.tailNumber(), fault.repairTime().toMinutes()));
        bus.subscribe(FlightDelay.class, delay -> line("  ! %s needs %d min more (%s)",
                delay.flightNumber(), delay.extraTime().toMinutes(), label(delay.cause())));
        bus.subscribe(MaintenanceStarted.class, started -> line("  ! %s grounded for its regular check",
                started.aircraft()));
        bus.subscribe(ReserveCalled.class, called -> line("  ! %s is sick before flight %s; replaced by %s",
                called.sick(), called.firstFlight().number(),
                called.replacement().map(CrewMember::toString).orElse("someone on a day off")));
        return bus;
    }

    /**
     * Plays the scenario and accepts every delay.
     */
    SimulationResult simulate(Scenario scenario) throws OperationsException {
        line("");
        line("Simulated scenario: %s", scenario.name());
        SimulationResult result = engine.run(scenario);
        printResult(result);
        return result;
    }

    /**
     * Plays the scenario without and with recovery, and tells the passengers what happens to their flights.
     */
    void disrupt(Scenario scenario) throws OperationsException {
        SimulationResult withoutRecovery = simulate(scenario);
        Recovery recovery = recover(scenario);
        printRecovery(withoutRecovery, recovery);
        notifyPassengers(recovery.result().day());
    }

    Recovery recover(Scenario scenario) throws OperationsException {
        return recoveryEngine.recover(scenario);
    }

    private void notifyPassengers(OperationsDay day) {
        List<Notification> notifications = notices.write(day, compensation.claimsFor(day));
        AtomicInteger passengersReached = new AtomicInteger();
        // instead of a real e-mail or text message, the channel only counts who would get one
        try (NotificationService service = new NotificationService(
                notification -> passengersReached.addAndGet(notification.recipients()), NOTIFICATION_WORKERS)) {
            for (Notification notification : notifications) {
                service.send(notification);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        line("  Passengers notified: %,d on %d flights", passengersReached.get(), notifications.size());
        for (Notification example : notifications.subList(0, Math.min(EXAMPLES_TO_PRINT, notifications.size()))) {
            line("    \"%s\"", example.message());
        }
    }

    private void printRecovery(SimulationResult withoutRecovery, Recovery recovery) {
        if (recovery.decisions().isEmpty()) {
            line("  Recovery: no change is worth it (plans compared: %,d)", recovery.plansCompared());
            return;
        }
        line("  Recovery (plans compared: %,d):", recovery.plansCompared());
        for (Decision decision : recovery.decisions()) {
            StringJoiner actions = new StringJoiner(", ");
            decision.plan().actions().forEach(action -> actions.add(action.toString()));
            line("    %s %s, saves EUR %,d", decision.time().atZone(localZone).toLocalTime(), actions,
                    decision.savedEuros());
        }
        OpsReport report = new OpsReport(recovery.result().day().outcomes());
        line("  On time with recovery: %d of %d flights, %d cancelled", report.onTimeFlights(),
                report.scheduledFlights(), report.cancelledFlights());

        Cost before = costModel.costOf(withoutRecovery);
        Cost after = costModel.costOf(recovery.result());
        line("  %-24s %12s %12s", "Cost in EUR", "without", "with");
        before.eurosByTerm().forEach((term, euros) ->
                line("    %-22s %,12d %,12d", term, euros, after.eurosByTerm().get(term)));
        line("    %-22s %,12d %,12d", "Total", before.totalEuros(), after.totalEuros());
    }

    /**
     * Stops the threads that compare recovery plans.
     */
    @Override
    public void close() {
        scorer.close();
    }

    private void printResult(SimulationResult result) {
        OperationsDay day = result.day();
        OpsReport report = new OpsReport(day.outcomes());
        line("  On time: %d of %d flights (%.1f%%)", report.onTimeFlights(), report.scheduledFlights(),
                100 * report.onTimeRate());
        report.delayMinutesByCause().forEach((cause, minutes) -> {
            if (minutes > 0) {
                line("  Delay, %s: %d min", label(cause), minutes);
            }
        });

        new CrewReportPrinter(out).print(new CrewReport(result.duties(), day));

        CompensationReport owed = new CompensationReport(compensation.claimsFor(day));
        line("  Owed to passengers: EUR %,d for %d flights", owed.totalEuros(), owed.flights());
        owed.eurosByPolicy().forEach((policy, euros) -> line("    %s: EUR %,d", policy, euros));
    }

    private static String label(DelayCause cause) {
        return cause.label().toLowerCase(Locale.ROOT);
    }

    private void line(String format, Object... values) {
        out.printf(Locale.ROOT, format + "%n", values);
    }
}
