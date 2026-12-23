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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
    void printsASummaryOfTheSampleAirline() {
        assertTrue(run(Fixtures.sampleDataFolder()));

        String output = out.toString(StandardCharsets.UTF_8);
        assertTrue(output.startsWith(AirOpsApplication.banner()));
        assertTrue(output.contains("Fictional Airline: 15 airports, 12 aircraft"));
        assertTrue(output.contains("YR-PBL (B787) OTP-JFK-OTP"));
        assertTrue(output.contains("Crew: 146 on duty, 10 in reserve"));
        assertTrue(output.contains("Flights: 74 scheduled, 70 operated, 4 cancelled"));
        assertTrue(output.contains("Simulated scenario: aircraft fault"));
        assertTrue(output.contains("Owed to passengers: EUR 201,600 for 5 flights"));
        assertTrue(output.contains("is sick before flight PBK165; replaced by someone on a day off"));
        assertTrue(output.contains("09:00 cancel PBK129 OTP-FCO, cancel PBK130 FCO-OTP, saves EUR 85,800"));
        assertTrue(output.contains("Recovery: no change is worth it"));
        assertTrue(output.contains("US DOT refund: EUR 39,600"));
        assertEquals("", err.toString(StandardCharsets.UTF_8));
    }

    @Test
    void reportsMissingFiles() {
        assertFalse(run(emptyFolder));

        assertTrue(err.toString(StandardCharsets.UTF_8).startsWith("Cannot read the data files"));
    }

    @Test
    void reportsInvalidData() throws IOException {
        Files.writeString(emptyFolder.resolve("airports.csv"), "");

        assertFalse(run(emptyFolder));

        assertTrue(err.toString(StandardCharsets.UTF_8)
                .startsWith("Invalid data: airports.csv, line 1: the file is empty"));
    }

    @Test
    void mainPrintsToStandardOutput() {
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
        try {
            AirOpsApplication.main(new String[] {Fixtures.sampleDataFolder().toString()});
        } finally {
            System.setOut(originalOut);
        }

        assertTrue(out.toString(StandardCharsets.UTF_8).contains(AirOpsApplication.NAME));
    }

    private boolean run(Path dataFolder) {
        return AirOpsApplication.run(dataFolder,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }
}
