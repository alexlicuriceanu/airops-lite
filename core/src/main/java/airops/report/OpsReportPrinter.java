package airops.report;

import java.io.PrintStream;
import java.util.Locale;

/**
 * Writes an {@link OpsReport} as text.
 */
public final class OpsReportPrinter {

    private final PrintStream out;

    public OpsReportPrinter(PrintStream out) {
        this.out = out;
    }

    public void print(OpsReport report) {
        if (report.scheduledFlights() == 0) {
            line("No flights to report on");
            return;
        }
        printTotals(report);
        printDelays(report);
        printActivity(report);
    }

    private void printTotals(OpsReport report) {
        line("Flights: %d scheduled, %d operated, %d cancelled", report.scheduledFlights(),
                report.operatedFlights(), report.cancelledFlights());
        line("On time (less than %d min late): %d flights, %.1f%%", OpsReport.LATE_FROM.toMinutes(),
                report.onTimeFlights(), 100 * report.onTimeRate());
        report.cancellationsByCause().forEach((cause, flights) ->
                line("Cancelled, %s: %s", cause.label().toLowerCase(Locale.ROOT), flights));
    }

    private void printDelays(OpsReport report) {
        heading("Delay minutes by cause");
        report.delayMinutesByCause().forEach((cause, minutes) -> line("  %-22s %5d", cause.label(), minutes));

        heading("Average delay by departure hour (local time)");
        report.delayByDepartureHour().forEach((hour, delay) ->
                line("  %02d:00  %5.1f min  (flights: %d)", hour, delay.averageMinutes(), delay.flights()));

        heading("Departure airports, highest average delay first");
        report.airportsByDelay().forEach(entry ->
                line("  %s  %5.1f min  (flights: %d)", entry.airport(), entry.averageMinutes(), entry.delay().flights()));
    }

    private void printActivity(OpsReport report) {
        heading("Departures and arrivals by airport");
        report.movementsByAirport().forEach((airport, movements) -> line("  %s  %3d", airport, movements));

        heading("Hours flown by aircraft");
        report.blockTimeByAircraft().forEach((aircraft, time) ->
                line("  %-14s %2d h %02d min", aircraft, time.toHours(), time.toMinutesPart()));
    }

    private void heading(String text) {
        line("");
        line(text);
    }

    private void line(String format, Object... values) {
        out.printf(Locale.ROOT, format + "%n", values);
    }
}
