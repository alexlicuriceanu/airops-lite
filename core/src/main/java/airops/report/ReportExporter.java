package airops.report;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * Writes an {@link OpsReport}. This class decides what is written and in which order; the subclasses decide what
 * it looks like.
 */
public abstract class ReportExporter {

    /**
     * Writes the whole report.
     */
    public final void export(OpsReport report, Appendable out) throws IOException {
        writeStart(out);
        for (ReportTable table : tablesOf(report)) {
            if (!table.rows().isEmpty()) {
                writeTable(table, out);
            }
        }
    }

    /**
     * Writes what comes before the first table. Nothing, unless a subclass needs it.
     */
    protected void writeStart(Appendable out) throws IOException {
        // nothing by default
    }

    protected abstract void writeTable(ReportTable table, Appendable out) throws IOException;

    private static List<ReportTable> tablesOf(OpsReport report) {
        return List.of(totals(report), cancellations(report), delayCauses(report), departureHours(report),
                airports(report), movements(report), aircraft(report));
    }

    private static ReportTable totals(OpsReport report) {
        String onTimeRate = report.scheduledFlights() == 0 ? "-" : decimal(100 * report.onTimeRate());
        return new ReportTable("Flights", List.of("total", "value"), List.of(
                List.of("Scheduled", String.valueOf(report.scheduledFlights())),
                List.of("Operated", String.valueOf(report.operatedFlights())),
                List.of("Cancelled", String.valueOf(report.cancelledFlights())),
                List.of("Less than %d min late".formatted(OpsReport.LATE_FROM.toMinutes()),
                        String.valueOf(report.onTimeFlights())),
                List.of("On time, percent", onTimeRate)));
    }

    private static ReportTable cancellations(OpsReport report) {
        return new ReportTable("Cancellations by cause", List.of("cause", "flights"),
                report.cancellationsByCause().entrySet().stream()
                        .map(entry -> List.of(entry.getKey().label(), String.valueOf(entry.getValue().size())))
                        .toList());
    }

    private static ReportTable delayCauses(OpsReport report) {
        return new ReportTable("Delay by cause", List.of("cause", "minutes"),
                report.delayMinutesByCause().entrySet().stream()
                        .map(entry -> List.of(entry.getKey().label(), String.valueOf(entry.getValue())))
                        .toList());
    }

    private static ReportTable departureHours(OpsReport report) {
        return new ReportTable("Delay by departure hour (local time)",
                List.of("hour", "average minutes", "flights"),
                report.delayByDepartureHour().entrySet().stream()
                        .map(entry -> delayRow("%02d:00".formatted(entry.getKey()), entry.getValue()))
                        .toList());
    }

    private static ReportTable airports(OpsReport report) {
        return new ReportTable("Departure airports, highest average delay first",
                List.of("airport", "average minutes", "flights"),
                report.airportsByDelay().stream()
                        .map(entry -> delayRow(entry.airport().code(), entry.delay()))
                        .toList());
    }

    private static ReportTable movements(OpsReport report) {
        return new ReportTable("Departures and arrivals by airport", List.of("airport", "flights"),
                report.movementsByAirport().entrySet().stream()
                        .map(entry -> List.of(entry.getKey().code(), String.valueOf(entry.getValue())))
                        .toList());
    }

    private static ReportTable aircraft(OpsReport report) {
        return new ReportTable("Time flown by aircraft", List.of("aircraft", "hours"),
                report.blockTimeByAircraft().entrySet().stream()
                        .map(entry -> List.of(entry.getKey().toString(), hours(entry.getValue())))
                        .toList());
    }

    private static List<String> delayRow(String label, DelayStatistics delay) {
        return List.of(label, decimal(delay.averageMinutes()), String.valueOf(delay.flights()));
    }

    private static String hours(Duration duration) {
        return "%d:%02d".formatted(duration.toHours(), duration.toMinutesPart());
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
