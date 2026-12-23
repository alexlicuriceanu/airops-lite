package airops.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import airops.airline.Airline;
import airops.common.DataFormatException;
import airops.common.OperationsException;
import airops.crew.CrewPlan;
import airops.fixtures.Fixtures;
import airops.fleet.AircraftUsage;
import airops.network.DelayCause;
import airops.simulation.AirportClosure;
import airops.simulation.CrewSickness;
import airops.simulation.FlightDelay;
import airops.simulation.Scenario;
import airops.simulation.TechnicalFault;

class ScenarioLoaderTest {

    private static final String HEADER = "type,time,target,minutes,cause\n";
    private static final Instant NINE_IN_BUCHAREST = Instant.parse("2027-06-14T06:00:00Z");

    private static Airline airline;
    private static CrewPlan crewPlan;

    @TempDir
    private Path folder;

    @BeforeAll
    static void loadSampleAirline() throws IOException, OperationsException {
        airline = new AirlineLoader().load("Fictional Airline", Fixtures.sampleDataFolder());
        crewPlan = new CrewPlanLoader().load(airline, Fixtures.sampleDataFolder());
    }

    @Test
    void loadsEveryTypeOfDisruption() throws IOException, OperationsException {
        Path file = write("very_bad_day.csv", """
                FLIGHT_DELAY,2027-06-14T09:00+03:00,PBK101,30,SECURITY
                TECHNICAL_FAULT,2027-06-14T09:00+03:00,YR-PBA,60,
                AIRPORT_CLOSURE,2027-06-14T09:00+03:00,OTP,90,WEATHER
                CREW_SICKNESS,2027-06-14T09:00+03:00,CP001,,
                """);

        assertEquals(new Scenario("very bad day", List.of(
                new FlightDelay(NINE_IN_BUCHAREST, "PBK101", Duration.ofMinutes(30), DelayCause.SECURITY),
                new TechnicalFault(NINE_IN_BUCHAREST, "YR-PBA", Duration.ofMinutes(60)),
                new AirportClosure(NINE_IN_BUCHAREST, "OTP", Duration.ofMinutes(90), DelayCause.WEATHER),
                new CrewSickness(NINE_IN_BUCHAREST, "CP001"))),
                new ScenarioLoader(airline, crewPlan).load(file));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "FLIGHT_DELAY,2027-06-14T09:00+03:00,X1,30,WEATHER | Unknown flight: X1",
        "TECHNICAL_FAULT,2027-06-14T09:00+03:00,YR-XXX,30, | Unknown aircraft: YR-XXX",
        "AIRPORT_CLOSURE,2027-06-14T09:00+03:00,XXX,30,WEATHER | Unknown airport: XXX",
        "CREW_SICKNESS,2027-06-14T09:00+03:00,CP999,, | Unknown crew member: CP999",
        "STRIKE,2027-06-14T09:00+03:00,OTP,30,WEATHER | Unknown type of disruption: STRIKE",
        "AIRPORT_CLOSURE,2027-06-14T09:00,OTP,30,WEATHER | invalid value for time: 2027-06-14T09:00",
        "AIRPORT_CLOSURE,2027-06-14T09:00+03:00,OTP,0,WEATHER | A disruption must last longer than zero minutes"
    })
    void pointsToTheLineWithInvalidData(String line, String expectedProblem) throws IOException {
        Path file = write("test.csv", line);

        DataFormatException e = assertThrows(DataFormatException.class, () -> new ScenarioLoader(airline, crewPlan).load(file));

        assertEquals("test.csv, line 2: " + expectedProblem, e.getMessage());
    }

    @Test
    void loadsAFolderInOrderOfFileName() throws IOException, OperationsException {
        write("b.csv", "");
        write("a.csv", "");
        Files.writeString(folder.resolve("notes.txt"), "not a scenario");

        List<String> names = new ArrayList<>();
        for (Scenario scenario : new ScenarioLoader(airline, crewPlan).loadAll(folder)) {
            names.add(scenario.name());
        }
        assertEquals(List.of("a", "b"), names);
    }

    @Test
    void loadsTheUsageOfTheFleet() throws IOException, OperationsException {
        Path file = Files.writeString(folder.resolve("maintenance.csv"),
                "tail_number,hours_since_check,cycles_since_check\nYR-PBA,120,100\n");

        assertEquals(List.of(new AircraftUsage(airline.findAircraft("YR-PBA").orElseThrow(), Duration.ofHours(120), 100)),
                new UsageLoader(airline).load(file));
    }

    @Test
    void refusesTheUsageOfAnUnknownAircraft() throws IOException {
        Path file = Files.writeString(folder.resolve("maintenance.csv"),
                "tail_number,hours_since_check,cycles_since_check\nYR-XXX,120,100\n");

        assertThrows(DataFormatException.class, () -> new UsageLoader(airline).load(file));
    }

    private Path write(String fileName, String lines) throws IOException {
        return Files.writeString(folder.resolve(fileName), HEADER + lines);
    }
}
