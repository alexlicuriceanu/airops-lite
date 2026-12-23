package airops.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.crew.CrewPlan;
import airops.fleet.MaintenanceProgram;
import airops.fleet.MaintenanceTracker;
import airops.io.AirlineLoader;
import airops.io.CrewPlanLoader;
import airops.io.OutcomeLoader;
import airops.io.ScenarioLoader;
import airops.io.UsageLoader;
import airops.network.OperationsDay;
import airops.network.Rotation;
import airops.network.Schedule;
import airops.report.CrewReport;
import airops.report.CrewReportPrinter;
import airops.report.OpsReport;
import airops.report.OpsReportPrinter;

/**
 * Entry point of pushback-lite.
 * <p>
 * For now it loads the airline from a data folder, prints its schedule and a report on a recorded day, and simulates
 * every scenario without and with recovery; the {@code simulate}, {@code disrupt}, {@code report} and
 * {@code export} commands arrive in a later milestone.
 */
public final class AirOpsApplication {

    static final String NAME = "pushback-lite";
    static final String DESCRIPTION = "airline operations simulator and disruption recovery engine";

    private static final String AIRLINE_NAME = "Fictional Airline";
    private static final String DEFAULT_DATA_FOLDER = "data";

    private AirOpsApplication() {
        // entry point only: not meant to be instantiated
    }

    /**
     * @param args the data folder, or nothing to use {@code data} in the current folder
     */
    public static void main(String[] args) {
        Path dataFolder = Path.of(args.length > 0 ? args[0] : DEFAULT_DATA_FOLDER);
        if (!run(dataFolder, System.out, System.err)) {
            System.exit(1);
        }
    }

    /**
     * Loads the airline and its recorded day, and prints a summary of both.
     *
     * @return whether the data could be loaded
     */
    static boolean run(Path dataFolder, PrintStream out, PrintStream err) {
        out.println(banner());
        try {
            Airline airline = new AirlineLoader().load(AIRLINE_NAME, dataFolder);
            CrewPlan crewPlan = new CrewPlanLoader().load(airline, dataFolder);
            printSummary(airline, crewPlan, out);
            printReport(loadRecordedDay(airline.schedule(), dataFolder), crewPlan, out);
            try (ScenarioRunner runner =
                         new ScenarioRunner(airline, loadMaintenance(airline, dataFolder), crewPlan, out)) {
                runner.run(new ScenarioLoader(airline, crewPlan).loadAll(dataFolder.resolve("scenarios")));
            }
            return true;
        } catch (IOException e) {
            err.println("Cannot read the data files: " + e);
        } catch (OperationsException e) {
            err.println("Invalid data: " + e.getMessage());
        }
        return false;
    }

    static String banner() {
        return NAME + ": " + DESCRIPTION;
    }

    private static void printSummary(Airline airline, CrewPlan crewPlan, PrintStream out) {
        out.printf("%s: %d airports, %d aircraft, %d flights%n", airline.name(),
                airline.airports().size(), airline.fleet().size(), airline.schedule().flights().size());
        for (Rotation rotation : airline.schedule().rotations()) {
            out.println("  " + rotation);
        }
        out.printf("Crew: %d on duty, %d in reserve%n", crewPlan.roster().duties().size(), crewPlan.reserves().size());
    }

    private static OperationsDay loadRecordedDay(Schedule schedule, Path dataFolder)
            throws IOException, OperationsException {
        return OperationsDay.of(schedule, new OutcomeLoader(schedule).load(dataFolder.resolve("outcomes.csv")));
    }

    private static MaintenanceTracker loadMaintenance(Airline airline, Path dataFolder)
            throws IOException, OperationsException {
        return new MaintenanceTracker(MaintenanceProgram.STANDARD,
                new UsageLoader(airline).load(dataFolder.resolve("maintenance.csv")));
    }

    private static void printReport(OperationsDay day, CrewPlan crewPlan, PrintStream out) {
        out.println();
        out.println("Report on the recorded day");
        new OpsReportPrinter(out).print(new OpsReport(day.outcomes()));
        out.println();
        out.println("Crew");
        new CrewReportPrinter(out).print(new CrewReport(crewPlan.roster().duties(), day));
    }
}
