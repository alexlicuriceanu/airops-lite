package airops.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import airops.airline.Airline;
import airops.common.DataFormatException;
import airops.common.IncompleteCrewException;
import airops.common.OperationsException;
import airops.crew.CabinCrew;
import airops.crew.Captain;
import airops.crew.CrewMember;
import airops.crew.CrewPlan;
import airops.crew.FirstOfficer;
import airops.crew.LastDuty;
import airops.fixtures.Fixtures;

class CrewPlanLoaderTest {

    private static final String CREW = """
            id,name,role,type_ratings,home_base,location,last_duty_end,last_duty_minutes
            C1,Ana,CAPTAIN,A320 A330,OTP,JFK,2027-06-13T18:00+03:00,480
            F1,Dan,FIRST_OFFICER,A320,OTP,OTP,2027-06-13T18:00+03:00,480
            K1,Ion,CABIN_CREW,,OTP,OTP,2027-06-13T12:00+03:00,480
            """;
    private static final String ROSTER = "crew_id,flights\n";

    private static Airline airline;

    @TempDir
    private Path folder;

    @BeforeAll
    static void loadSampleAirline() throws IOException, OperationsException {
        airline = new AirlineLoader().load("Fictional Airline", Fixtures.sampleDataFolder());
    }

    @Test
    void theSampleRosterIsLegalAndComplete() throws IOException, OperationsException {
        CrewPlan plan = new CrewPlanLoader().load(airline, Fixtures.sampleDataFolder());

        assertEquals(146, plan.roster().duties().size());
        assertEquals(10, plan.reserves().size());
    }

    @Test
    void loadsEveryRole() throws IOException, OperationsException {
        var crew = new CrewLoader(airline).load(Files.writeString(folder.resolve("crew.csv"), CREW));

        CrewMember captain = assertInstanceOf(Captain.class, crew.get(0));
        assertEquals("Ana", captain.profile().name());
        assertEquals("JFK", captain.profile().location().code());
        assertEquals(new LastDuty(Instant.parse("2027-06-13T15:00:00Z"), Duration.ofHours(8)),
                captain.profile().lastDuty());
        assertTrue(captain.isQualifiedFor(airline.findAircraft("YR-PBK").orElseThrow()));
        assertFalse(captain.isQualifiedFor(airline.findAircraft("YR-PBL").orElseThrow()));
        assertInstanceOf(FirstOfficer.class, crew.get(1));
        assertInstanceOf(CabinCrew.class, crew.get(2));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "C9,Ana,PURSER,,OTP,OTP,2027-06-13T18:00+03:00,480 | Unknown role: PURSER",
        "C9,Ana,CAPTAIN,A320,XXX,OTP,2027-06-13T18:00+03:00,480 | Unknown airport: XXX",
        "C9,Ana,CABIN_CREW,,OTP,OTP,2027-06-13T18:00+03:00,-1 | A duty cannot have a negative length"
    })
    void pointsToTheLineWithAnInvalidCrewMember(String line, String expectedProblem) throws IOException {
        write(CREW + line, ROSTER);

        DataFormatException e = assertThrows(DataFormatException.class, this::load);

        assertEquals("crew.csv, line 5: " + expectedProblem, e.getMessage());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "K9,PBK127 PBK128 | Unknown crew member: K9",
        "K1,PBK127 PBK999 | Unknown flight: PBK999"
    })
    void pointsToTheLineWithAnInvalidDuty(String line, String expectedProblem) throws IOException {
        write(CREW, ROSTER + line);

        DataFormatException e = assertThrows(DataFormatException.class, this::load);

        assertEquals("roster.csv, line 2: " + expectedProblem, e.getMessage());
    }

    @Test
    void refusesARosterThatLeavesFlightsWithoutCrew() throws IOException {
        write(CREW, ROSTER + "K1,PBK127 PBK128\n");

        assertThrows(IncompleteCrewException.class, this::load);
    }

    private void write(String crew, String roster) throws IOException {
        Files.writeString(folder.resolve("crew.csv"), crew);
        Files.writeString(folder.resolve("roster.csv"), roster);
    }

    private CrewPlan load() throws IOException, OperationsException {
        return new CrewPlanLoader().load(airline, folder);
    }
}
