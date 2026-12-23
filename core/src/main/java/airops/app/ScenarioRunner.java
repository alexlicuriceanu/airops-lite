package airops.app;

import java.io.PrintStream;
import java.util.List;
import java.util.Locale;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.compensation.CompensationCalculator;
import airops.compensation.Eu261Policy;
import airops.compensation.UsDotRefundPolicy;
import airops.crew.CrewMember;
import airops.crew.CrewPlan;
import airops.fleet.MaintenanceTracker;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.OperationsDay;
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
 * Simulates scenarios and prints a short summary of each.
 */
final class ScenarioRunner {

    /** Assumptions about passengers, until bookings are modelled. */
    private static final int PERCENT_OF_SEATS_SOLD = 80;
    private static final int AVERAGE_US_FARE_EUROS = 450;
    private static final int PERCENT_NOT_TRAVELLING_WHEN_VERY_LATE = 20;

    private final PrintStream out;
    private final SimulationEngine engine;
    private final CompensationCalculator compensation = new CompensationCalculator(
            List.of(new Eu261Policy(),
                    new UsDotRefundPolicy(AVERAGE_US_FARE_EUROS, PERCENT_NOT_TRAVELLING_WHEN_VERY_LATE)),
            ScenarioRunner::estimatePassengers);

    ScenarioRunner(Airline airline, MaintenanceTracker maintenance, CrewPlan crewPlan, PrintStream out) {
        this.out = out;
        this.engine = new SimulationEngine(airline.schedule(), maintenance, crewPlan, printingEventBus());
    }

    private static int estimatePassengers(Flight flight) {
        return flight.aircraft().spec().seats() * PERCENT_OF_SEATS_SOLD / 100;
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

    void run(List<Scenario> scenarios) throws OperationsException {
        for (Scenario scenario : scenarios) {
            line("");
            line("Simulated scenario: %s", scenario.name());
            printResult(engine.run(scenario));
        }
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
