package airops.report;

import java.io.PrintStream;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

/**
 * Writes a {@link CrewReport} as text.
 */
public final class CrewReportPrinter {

    private final PrintStream out;

    public CrewReportPrinter(PrintStream out) {
        this.out = out;
    }

    public void print(CrewReport report) {
        StringJoiner averages = new StringJoiner(", ");
        report.averageByRole().forEach((role, average) ->
                averages.add(role.toLowerCase(Locale.ROOT) + " " + format(average)));
        line("  Average duty: %s", averages);

        List<DutyTime> overLimit = report.overLimit();
        line("  Crew over their duty limit: %d", overLimit.size());
        if (!overLimit.isEmpty()) {
            DutyTime longest = overLimit.get(0);
            line("    longest: %s, %s instead of %s", longest.crewMember(), format(longest.actual()),
                    format(longest.limit()));
        }
    }

    private static String format(Duration duration) {
        return "%d h %02d min".formatted(duration.toHours(), duration.toMinutesPart());
    }

    private void line(String format, Object... values) {
        out.printf(Locale.ROOT, format + "%n", values);
    }
}
