package airops.app;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import airops.compensation.CompensationCalculator;
import airops.network.DelayCause;
import airops.recovery.Cost;
import airops.recovery.CostModel;
import airops.report.CompensationReport;
import airops.report.CrewReport;
import airops.report.OpsReport;
import airops.simulation.SimulationResult;

/**
 * Compares the results of a scenario in a table, with one column for each result.
 */
final class ResultTable {

    private static final int LABEL_WIDTH = 28;
    private static final int COLUMN_WIDTH = 18;

    /** One result, seen from the angle of each report. */
    private record Column(OpsReport operations, CrewReport crew, CompensationReport compensation, Cost cost) {
    }

    private final CompensationCalculator compensation;
    private final CostModel costModel;

    ResultTable(CompensationCalculator compensation, CostModel costModel) {
        this.compensation = compensation;
        this.costModel = costModel;
    }

    /**
     * @param titles the title of each column
     * @return the lines of the table
     */
    List<String> compare(List<String> titles, List<SimulationResult> results) {
        List<Column> columns = new ArrayList<>();
        for (SimulationResult result : results) {
            columns.add(new Column(new OpsReport(result.day().outcomes()),
                    new CrewReport(result.duties(), result.day()),
                    new CompensationReport(compensation.claimsFor(result.day())), costModel.costOf(result)));
        }

        List<String> lines = new ArrayList<>();
        lines.add(line("", titles));
        lines.add(row("Flights on time", columns, column -> column.operations().onTimeFlights()
                + " of " + column.operations().scheduledFlights()));
        lines.add(row("Flights cancelled", columns, column -> number(column.operations().cancelledFlights())));
        lines.add(row("Flights owed compensation", columns, column -> number(column.compensation().flights())));
        lines.add(row("Crew over their duty limit", columns, column -> number(column.crew().overLimit().size())));

        lines.add("");
        lines.add("  Delay, all flights added up");
        for (DelayCause cause : DelayCause.values()) {
            addUnlessZero(lines, cause.label(), columns,
                    column -> column.operations().delayMinutesByCause().get(cause), ResultTable::hours);
        }
        lines.add(row("  Total", columns, column -> hours(totalDelay(column))));

        lines.add("");
        lines.add("  Cost in EUR");
        for (String term : columns.get(0).cost().eurosByTerm().keySet()) {
            addUnlessZero(lines, term, columns, column -> column.cost().eurosByTerm().get(term), ResultTable::number);
        }
        lines.add(row("  Total", columns, column -> number(column.cost().totalEuros())));
        return lines;
    }

    private static long totalDelay(Column column) {
        long total = 0;
        for (long minutes : column.operations().delayMinutesByCause().values()) {
            total += minutes;
        }
        return total;
    }

    /**
     * Rows in which nothing happened would only distract.
     */
    private static void addUnlessZero(List<String> lines, String label, List<Column> columns,
                                      Function<Column, Long> value, Function<Long, String> format) {
        for (Column column : columns) {
            if (value.apply(column) != 0) {
                lines.add(row("  " + label, columns, value.andThen(format)));
                return;
            }
        }
    }

    private static String row(String label, List<Column> columns, Function<Column, String> value) {
        List<String> values = new ArrayList<>();
        for (Column column : columns) {
            values.add(value.apply(column));
        }
        return line(label, values);
    }

    private static String line(String label, List<String> values) {
        StringBuilder line = new StringBuilder("  ").append(("%-" + LABEL_WIDTH + "s").formatted(label));
        for (String value : values) {
            line.append(("%" + COLUMN_WIDTH + "s").formatted(value));
        }
        return line.toString();
    }

    private static String hours(long minutes) {
        Duration duration = Duration.ofMinutes(minutes);
        return "%d h %02d min".formatted(duration.toHours(), duration.toMinutesPart());
    }

    private static String number(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }
}
