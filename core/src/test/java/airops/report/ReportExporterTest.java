package airops.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import airops.fixtures.SmallDay;

/**
 * Exports the report on the small day, whose numbers were worked out by hand.
 */
class ReportExporterTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "Flights",
        "  Scheduled                  6",
        "  Less than 15 min late      2",
        "  On time, percent        33.3",
        "  Airline        2",
        "  Late incoming aircraft       14",
        "  08:00             10.0        2",
        "  LHR                 15.0        1",
        "  OTP            4",
        "  YR-TSB (A320)    6:25"
    })
    void textLinesUpInColumns(String expectedLine) throws IOException {
        List<String> lines = export(new TextExporter(), new OpsReport(SmallDay.OUTCOMES)).lines().toList();

        assertTrue(lines.contains(expectedLine), () -> "Missing line: " + expectedLine + " in " + lines);
    }

    @Test
    void csvHasOneValueOnEachLine() throws IOException {
        List<String> lines = export(new CsvExporter(), new OpsReport(SmallDay.OUTCOMES)).lines().toList();

        assertEquals("table,row,column,value", lines.get(0));
        assertEquals("Flights,Scheduled,value,6", lines.get(1));
        assertTrue(lines.contains("Flights,\"On time, percent\",value,33.3"));
        assertTrue(lines.contains("Delay by departure hour (local time),08:00,average minutes,10.0"));
        assertTrue(lines.contains("Delay by departure hour (local time),08:00,flights,2"));
        assertTrue(lines.contains("\"Departure airports, highest average delay first\",LHR,average minutes,15.0"));
        assertTrue(lines.contains("Time flown by aircraft,YR-TSB (A320),hours,6:25"));
    }

    @Test
    void emptyTablesAreLeftOut() throws IOException {
        String text = export(new TextExporter(), new OpsReport(List.of()));

        assertTrue(text.contains("On time, percent"));
        assertFalse(text.contains("Departure airports"));
    }

    @Test
    void csvValuesWithSpecialCharactersAreQuoted() throws IOException {
        StringBuilder out = new StringBuilder();
        new CsvExporter().writeTable(new ReportTable("a \"b\"", List.of("x", "y"),
                List.of(List.of("two\nlines", "1,5"))), out);

        assertEquals("\"a \"\"b\"\"\",\"two\nlines\",y,\"1,5\"\n", out.toString());
    }

    @Test
    void everyRowNeedsAValueForEachColumn() {
        assertThrows(IllegalArgumentException.class,
                () -> new ReportTable("test", List.of("x", "y"), List.of(List.of("only one"))));
    }

    private static String export(ReportExporter exporter, OpsReport report) throws IOException {
        StringBuilder out = new StringBuilder();
        exporter.export(report, out);
        return out.toString();
    }
}
