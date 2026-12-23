package airops.app;

import java.io.IOException;
import java.io.PrintStream;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.network.OperationsDay;
import airops.network.Rotation;
import airops.report.CrewReport;
import airops.report.CrewReportPrinter;
import airops.report.CsvExporter;
import airops.report.OpsReport;
import airops.report.ReportExporter;
import airops.report.TextExporter;
import airops.simulation.Scenario;

/**
 * The commands of the application, by name.
 */
final class Commands {

    static final String USAGE = """
            Usage: [command] [--data <folder>]

              all                              everything below except export (the default)
              schedule                         the flights of each aircraft
              report                           how a recorded day went
              simulate [scenario]              play one scenario, or all, and accept every delay
              disrupt [scenario]               play one scenario, or all, and recover from it
              export <text|csv> <file> [scenario]
                                               write the report on the recorded day, or on a scenario
                                               after recovery, to a file
              help                             this text
            """;

    private static final Map<String, Command> COMMANDS = new LinkedHashMap<>();
    private static final Map<String, ReportExporter> EXPORTERS =
            Map.of("text", new TextExporter(), "csv", new CsvExporter());

    static {
        COMMANDS.put(CommandLine.DEFAULT_COMMAND, Commands::all);
        COMMANDS.put("schedule", Commands::schedule);
        COMMANDS.put("report", Commands::report);
        COMMANDS.put("simulate", Commands::simulate);
        COMMANDS.put("disrupt", Commands::disrupt);
        COMMANDS.put("export", Commands::export);
        COMMANDS.put("help", (line, out) -> out.print(USAGE));
    }

    private Commands() {
        // static methods only
    }

    /**
     * @throws UsageException if there is no command with this name
     */
    static Command find(String name) throws UsageException {
        Command command = COMMANDS.get(name);
        if (command == null) {
            throw new UsageException("Unknown command: " + name);
        }
        return command;
    }

    private static void all(CommandLine line, PrintStream out)
            throws IOException, OperationsException, UsageException {
        line.requireArguments(0, 0);
        schedule(line, out);
        out.println();
        report(line, out);
        disrupt(line, out);
    }

    private static void schedule(CommandLine line, PrintStream out)
            throws IOException, OperationsException, UsageException {
        line.requireArguments(0, 0);
        AirlineData data = AirlineData.load(line.dataFolder());
        Airline airline = data.airline();
        out.printf("%s: %d airports, %d aircraft, %d flights%n", airline.name(),
                airline.airports().size(), airline.fleet().size(), airline.schedule().flights().size());
        for (Rotation rotation : airline.schedule().rotations()) {
            out.println("  " + rotation);
        }
        out.printf("Crew: %d on duty, %d in reserve%n", data.crewPlan().roster().duties().size(),
                data.crewPlan().reserves().size());
    }

    private static void report(CommandLine line, PrintStream out)
            throws IOException, OperationsException, UsageException {
        line.requireArguments(0, 0);
        AirlineData data = AirlineData.load(line.dataFolder());
        out.println("Report on the recorded day");
        out.println();
        new TextExporter().export(new OpsReport(data.recordedDay().outcomes()), out);
        out.println("Crew");
        new CrewReportPrinter(out).print(
                new CrewReport(data.crewPlan().roster().duties(), data.recordedDay()));
    }

    private static void simulate(CommandLine line, PrintStream out)
            throws IOException, OperationsException, UsageException {
        line.requireArguments(0, 1);
        AirlineData data = AirlineData.load(line.dataFolder());
        try (ScenarioRunner runner = new ScenarioRunner(data, out)) {
            for (Scenario scenario : data.scenarios(line.argument(0))) {
                runner.simulate(scenario);
            }
        }
    }

    private static void disrupt(CommandLine line, PrintStream out)
            throws IOException, OperationsException, UsageException {
        line.requireArguments(0, 1);
        AirlineData data = AirlineData.load(line.dataFolder());
        try (ScenarioRunner runner = new ScenarioRunner(data, out)) {
            for (Scenario scenario : data.scenarios(line.argument(0))) {
                runner.disrupt(scenario);
            }
        }
    }

    private static void export(CommandLine line, PrintStream out)
            throws IOException, OperationsException, UsageException {
        line.requireArguments(2, 3);
        String format = line.arguments().get(0);
        ReportExporter exporter = EXPORTERS.get(format);
        if (exporter == null) {
            throw new UsageException("Unknown format: " + format + ". Choose text or csv");
        }
        AirlineData data = AirlineData.load(line.dataFolder());
        OperationsDay day = dayToExport(data, line.argument(2), out);

        Path file = Path.of(line.arguments().get(1));
        try (Writer writer = Files.newBufferedWriter(file)) {
            exporter.export(new OpsReport(day.outcomes()), writer);
        }
        out.println("Report written to " + file);
    }

    private static OperationsDay dayToExport(AirlineData data, Optional<String> scenarioName, PrintStream out)
            throws OperationsException, UsageException {
        if (scenarioName.isEmpty()) {
            return data.recordedDay();
        }
        Scenario scenario = data.scenario(scenarioName.get());
        try (ScenarioRunner runner = new ScenarioRunner(data, out)) {
            return runner.recover(scenario).result().day();
        }
    }
}
