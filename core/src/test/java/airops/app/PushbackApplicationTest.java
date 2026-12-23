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
        assertPrinted("Fictional Airline: 15 airports, 12 aircraft", "YR-PBL (B787) OTP-JFK-OTP",
                "Crew: 146 on duty, 10 in reserve", "Report on the recorded day",
                "Simulated scenario: aircraft fault", "Simulated scenario: normal day",
                "Recovery: no change is worth it");
        assertEquals("", errors());
    }

    @Test
    void scheduleShowsTheRotations() {
        assertEquals(AirOpsApplication.SUCCESS, run("schedule"));

        assertPrinted("YR-PBL (B787) OTP-JFK-OTP");
        assertFalse(output().contains("Report"));
    }

    @Test
    void reportShowsTheRecordedDay() {
        assertEquals(AirOpsApplication.SUCCESS, run("report"));

        assertPrinted("  Scheduled                 74", "  Cancelled                  4",
                "Crew over their duty limit: 16");
    }

    @Test
    void simulateAcceptsEveryDelay() {
        assertEquals(AirOpsApplication.SUCCESS, run("simulate", "bad_day"));

        assertPrinted("Simulated scenario: bad day", "OTP closed for 90 min (weather)", "US DOT refund: EUR 39,600");
        assertFalse(output().contains("Recovery"));
        assertFalse(output().contains("aircraft fault"));
    }

    @Test
    void disruptRecoversAndNotifiesPassengers() {
        assertEquals(AirOpsApplication.SUCCESS, run("disrupt", "aircraft_fault"));

        assertPrinted("Owed to passengers: EUR 201,600 for 5 flights",
                "09:00 cancel PBK129 OTP-FCO, cancel PBK130 FCO-OTP, saves EUR 85,800",
                "Passengers notified: 432 on 3 flights",
                "\"Your flight PBK129 to Rome is cancelled. You may be able to claim money: EU261.\"");
    }

    @Test
    void withoutANameEveryScenarioIsPlayed() {
        assertEquals(AirOpsApplication.SUCCESS, run("simulate"));

        assertPrinted("aircraft fault", "bad day", "crew sickness", "morning fog", "normal day",
                "replaced by someone on a day off");
    }

    @Test
    void exportWritesTheRecordedDay() throws IOException {
        Path file = emptyFolder.resolve("report.txt");

        assertEquals(AirOpsApplication.SUCCESS, run("export", "text", file.toString()));

        assertPrinted("Report written to " + file);
        assertTrue(Files.readString(file).contains("  Cancelled                  4"));
    }

    @Test
    void exportWritesAScenarioAfterRecovery() throws IOException {
        Path file = emptyFolder.resolve("report.csv");

        assertEquals(AirOpsApplication.SUCCESS, run("export", "csv", file.toString(), "aircraft_fault"));

        assertTrue(Files.readAllLines(file).contains("Flights,Cancelled,value,2"));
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
