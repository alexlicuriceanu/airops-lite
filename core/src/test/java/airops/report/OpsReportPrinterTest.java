package airops.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import airops.fixtures.SmallDay;

class OpsReportPrinterTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "Flights: 6 scheduled, 4 operated, 2 cancelled",
        "On time (less than 15 min late): 2 flights, 33.3%",
        "Cancelled, airline: [T5 OTP-CLJ, T6 CLJ-OTP]",
        "  Late incoming aircraft    14",
        "  08:00   10.0 min  (flights: 2)",
        "  LHR   15.0 min  (flights: 1)",
        "  OTP    4",
        "  YR-TSB (A320)   6 h 25 min"
    })
    void printsEveryPartOfTheReport(String expectedLine) {
        List<String> lines = print(new OpsReport(SmallDay.OUTCOMES)).lines().toList();

        assertTrue(lines.contains(expectedLine), () -> "Missing line: " + expectedLine + " in " + lines);
    }

    @Test
    void printsANoteWhenThereAreNoFlights() {
        assertEquals("No flights to report on", print(new OpsReport(List.of())).strip());
    }

    private static String print(OpsReport report) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        new OpsReportPrinter(new PrintStream(buffer, true, StandardCharsets.UTF_8)).print(report);
        return buffer.toString(StandardCharsets.UTF_8);
    }
}
