package airops.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import airops.fixtures.Fixtures;

class PushbackApplicationTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @TempDir
    private Path emptyFolder;

    @Test
    void bannerNamesTheApplication() {
        assertEquals("pushback-lite: airline operations simulator and disruption recovery engine",
                AirOpsApplication.banner());
    }

    @Test
    void withoutACommandEverythingIsPrinted() {
        assertEquals(AirOpsApplication.SUCCESS, run());

        assertTrue(output().startsWith(AirOpsApplication.banner()));
        assertPrinted("Fictional Airline: 15 airports, 12 aircraft", "YR-AAL (B787) OTP-JFK-OTP",
                "Crew: 132 on duty, 10 in reserve",
                "Report on the scenario \"bad day\", with recovery",
                "Report on the scenario \"normal day\", with recovery",
                "Scenario: aircraft fault", "Scenario: normal day",
                "Nothing: no change is worth it");
        assertFalse(output().contains("recorded day"));
        assertEquals("", errors());
    }

    @Test
    void scheduleShowsTheRotations() {
        assertEquals(AirOpsApplication.SUCCESS, run("schedule"));

        assertPrinted("YR-AAL (B787) OTP-JFK-OTP");
        assertFalse(output().contains("Report"));
    }

    @Test
    void reportShowsAScenarioAfterRecovery() {
        assertEquals(AirOpsApplication.SUCCESS, run("report", "aircraft_fault"));

        assertPrinted("Report on the scenario \"aircraft fault\", with recovery",
                "  Cancelled                  0", "Time flown by aircraft", "Crew over their duty limit: 6");
        assertFalse(output().contains("bad day"));
        assertFalse(output().contains("Resolution"));
    }

    @Test
    void withoutANameEveryScenarioIsReported() {
        assertEquals(AirOpsApplication.SUCCESS, run("report"));

        assertPrinted("\"aircraft fault\"", "\"bad day\"", "\"crew sickness\"", "\"morning fog\"",
                "\"normal day\"");
    }

    @Test
    void reportShowsTheRecordedDay() {
        assertEquals(AirOpsApplication.SUCCESS, run("report", "recorded_day"));

        assertPrinted("Report on the recorded day (from outcomes.csv, not simulated)", "  Scheduled                 50",
                "  Cancelled                  4",
                "Crew over their duty limit: 0");
    }

    @Test
    void simulateAcceptsEveryDelay() {
        assertEquals(AirOpsApplication.SUCCESS, run("simulate", "bad_day"));

        assertPrinted("Scenario: bad day", "Disruption (Bucharest time)",
                "  05:45  OTP closes until 07:15 (90 min, weather)",
                "  10:00  FA109 will need 45 min more at the gate (airline)",
                "  17:00  LHR closes until 19:00 (120 min, air traffic control)",
                "  Flights on time                       24 of 50");
        assertFalse(output().contains("With recovery"));
        assertFalse(output().contains("aircraft fault"));
    }

    @Test
    void disruptComparesTheDayWithAndWithoutRecovery() {
        assertEquals(AirOpsApplication.SUCCESS, run("disrupt", "aircraft_fault"));

        assertPrinted("Resolution (plans compared: 35)",
                "  09:30  YR-AAD breaks down; the repair lasts until 14:30 (300 min)",
                "  09:30  YR-AAG takes over FA119 OTP-FCO, FA120 FCO-OTP from YR-AAD",
                "         saves EUR 192,240",
                "    Compensation                         201,600            57,600");
    }

    @Test
    void withoutANameEveryScenarioIsPlayed() {
        assertEquals(AirOpsApplication.SUCCESS, run("simulate"));

        assertPrinted("aircraft fault", "bad day", "crew sickness", "morning fog", "normal day",
                "replaced by someone on a day off, ready at 18:00");
    }

    @Test
    void exportWritesTheRecordedDay() throws IOException {
        Path file = emptyFolder.resolve("report.txt");

        assertEquals(AirOpsApplication.SUCCESS, run("export", "text", file.toString(), "recorded_day"));

        assertPrinted("Report written to " + file);
        assertTrue(Files.readString(file).contains("  Cancelled                  4"));
    }

    @Test
    void exportWritesAScenarioAfterRecovery() throws IOException {
        Path file = emptyFolder.resolve("report.csv");

        assertEquals(AirOpsApplication.SUCCESS, run("export", "csv", file.toString(), "aircraft_fault"));

        assertTrue(Files.readAllLines(file).contains("Flights,Less than 15 min late,value,49"));
    }

    @Test
    void helpListsTheCommands() {
        assertEquals(AirOpsApplication.SUCCESS, run("help"));

        assertPrinted(Commands.USAGE);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "fly                    | Unknown command: fly",
        "simulate rain          | Unknown scenario: rain. Choose one of aircraft_fault, bad_day,",
        "simulate bad_day again | Wrong number of arguments for simulate",
        "export pdf report.pdf  | Unknown format: pdf. Choose text or csv",
        "export csv             | Wrong number of arguments for export",
        "report --verbose       | Unknown option: --verbose",
        "report --data          | --data needs a folder"
    })
    void aMistakeIsExplained(String arguments, String expectedMessage) {
        assertEquals(AirOpsApplication.USAGE_ERROR, run(arguments.split(" ")));

        assertTrue(errors().startsWith(expectedMessage), errors());
        assertTrue(errors().contains("Usage:"));
    }

    @Test
    void anImpossibleFileNameIsAMistakeToo() {
        assertEquals(AirOpsApplication.USAGE_ERROR, run("export", "csv", "a\0b"));
    }

    @Test
    void reportsMissingFiles() {
        assertEquals(AirOpsApplication.DATA_ERROR, runIn(emptyFolder, "report"));

        assertTrue(errors().startsWith("Cannot read or write a file"));
    }

    @Test
    void reportsInvalidData() throws IOException {
        Files.writeString(emptyFolder.resolve("airports.csv"), "");

        assertEquals(AirOpsApplication.DATA_ERROR, runIn(emptyFolder, "report"));

        assertTrue(errors().startsWith("Invalid data: airports.csv, line 1: the file is empty"));
    }

    @Test
    void mainPrintsToStandardOutput() {
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
        try {
            AirOpsApplication.main(new String[] {"help"});
        } finally {
            System.setOut(originalOut);
        }

        assertPrinted(AirOpsApplication.NAME);
    }

    /** Runs a command with the sample airline. */
    private int run(String... args) {
        return runIn(Fixtures.sampleDataFolder(), args);
    }

    private int runIn(Path dataFolder, String... args) {
        List<String> withFolder = new ArrayList<>(List.of("--data", dataFolder.toString()));
        withFolder.addAll(List.of(args));
        return AirOpsApplication.run(new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), withFolder.toArray(new String[0]));
    }

    private void assertPrinted(String... expected) {
        for (String text : expected) {
            assertTrue(output().contains(text), () -> "Missing: " + text + " in " + output());
        }
    }

    private String output() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String errors() {
        return err.toString(StandardCharsets.UTF_8);
    }
}
