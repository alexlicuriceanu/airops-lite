package airops.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import airops.airline.Airline;
import airops.common.DataFormatException;
import airops.common.DuplicateEntityException;
import airops.common.OperationsException;
import airops.common.TurnaroundTooShortException;
import airops.fixtures.Fixtures;
import airops.network.Airport;
import airops.network.Flight;
import airops.network.Region;
import airops.network.Rotation;

class AirlineLoaderTest {

    private static final String AIRPORTS = """
            code,name,city,country,region,time_zone,latitude,longitude,min_connection_minutes
            OTP,Otopeni,Bucharest,Romania,EU,Europe/Bucharest,44.5722,26.1022,45
            LHR,Heathrow,London,United Kingdom,NON_EU,Europe/London,51.4706,-0.4619,75
            """;
    private static final String AIRCRAFT = """
            tail_number,type
            YR-TSB,A320
            """;
    private static final String FLIGHTS = """
            number,origin,destination,departure_local,arrival_local,tail_number
            T1,OTP,LHR,2027-06-14T06:00,2027-06-14T07:00,YR-TSB
            T2,LHR,OTP,2027-06-14T07:40,2027-06-14T12:40,YR-TSB
            """;

    @TempDir
    private Path folder;

    @BeforeEach
    void writeValidFiles() throws IOException {
        write("airports.csv", AIRPORTS);
        write("aircraft.csv", AIRCRAFT);
        write("flights.csv", FLIGHTS);
    }

    @Test
    void loadsAnAirline() throws IOException, OperationsException {
        Airline airline = load();

        assertEquals("Test Air", airline.name());
        assertEquals(2, airline.airports().size());
        assertEquals(1, airline.fleet().size());
        assertEquals("YR-TSB (A320)", airline.findAircraft("YR-TSB").orElseThrow().toString());
        assertEquals("OTP-LHR-OTP", airline.schedule().findRotation("YR-TSB").orElseThrow().path());
    }

    @Test
    void readsEveryDetailOfAnAirport() throws IOException, OperationsException {
        Airport heathrow = load().findAirport("LHR").orElseThrow();

        assertEquals("Heathrow", heathrow.name());
        assertEquals("London", heathrow.city());
        assertEquals("United Kingdom", heathrow.country());
        assertEquals(Region.NON_EU, heathrow.region());
        assertEquals(51.4706, heathrow.coordinates().latitude());
        assertEquals(-0.4619, heathrow.coordinates().longitude());
        assertEquals(Duration.ofMinutes(75), heathrow.minimumConnection());
    }

    @Test
    void readsTimesInTheZoneOfEachAirport() throws IOException, OperationsException {
        Flight flight = load().schedule().findFlight("T1").orElseThrow();

        assertEquals("2027-06-14T06:00+03:00[Europe/Bucharest]", flight.scheduledDeparture().toString());
        assertEquals("2027-06-14T07:00+01:00[Europe/London]", flight.scheduledArrival().toString());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "airports.csv | EU,Europe/Bucharest | MARS,Europe/Bucharest | airports.csv, line 2: invalid value for region: MARS",
        "airports.csv | Europe/London       | Europe/Londn          | airports.csv, line 3: invalid value for time_zone: Europe/Londn",
        "airports.csv | 44.5722             | 144.5722              | airports.csv, line 2: latitude must be between -90 and 90, but was 144.5722",
        "airports.csv | LHR,                | lhr,                  | airports.csv, line 3: An airport code must be three capital letters, but was lhr",
        "airports.csv | latitude            | lat                   | airports.csv, line 2: there is no column named latitude",
        "aircraft.csv | A320                | A999                  | aircraft.csv, line 2: Unknown aircraft type: A999, expected one of [A320, A330, ATR72, B737, B787]",
        "flights.csv  | T1,OTP              | T1,XXX                | flights.csv, line 2: Unknown airport: XXX",
        "flights.csv  | 12:40,YR-TSB        | 12:40,YR-XXX          | flights.csv, line 3: Unknown aircraft: YR-XXX",
        "flights.csv  | 2027-06-14T06:00    | 6 o'clock             | flights.csv, line 2: invalid value for departure_local: 6 o'clock",
        "flights.csv  | 2027-06-14T06:00    | 2027-06-14T16:00      | flights.csv, line 2: Flight T1 must arrive after it departs",
        "flights.csv  | OTP,LHR             | OTP,OTP               | flights.csv, line 2: A route needs two different airports, but both are OTP"
    }, quoteCharacter = '`')
    void pointsToTheLineWithInvalidData(String file, String valid, String invalid, String expectedMessage)
            throws IOException {
        Path path = folder.resolve(file);
        Files.writeString(path, Files.readString(path).replaceFirst(valid, invalid));

        assertEquals(expectedMessage, assertThrows(DataFormatException.class, this::load).getMessage());
    }

    @Test
    void refusesADuplicateAirport() throws IOException {
        write("airports.csv", AIRPORTS + AIRPORTS.lines().toList().get(1));

        assertEquals("Duplicate airport: OTP",
                assertThrows(DuplicateEntityException.class, this::load).getMessage());
    }

    @Test
    void refusesAScheduleThatCannotBeFlown() throws IOException {
        write("flights.csv", FLIGHTS.replace("07:40", "07:39"));

        assertThrows(TurnaroundTooShortException.class, this::load);
    }

    @Test
    void reportsAMissingFile() throws IOException {
        Files.delete(folder.resolve("flights.csv"));

        assertThrows(IOException.class, this::load);
    }

    @Test
    void theSampleScheduleHasTimeToSpare() throws IOException, OperationsException {
        Airline airline = new AirlineLoader().load("Fictional Airline", Fixtures.sampleDataFolder());

        for (Rotation rotation : airline.schedule().rotations()) {
            Flight previous = null;
            for (Flight flight : rotation.flights()) {
                if (previous != null) {
                    Duration spare = Duration.between(previous.scheduledArrival(), flight.scheduledDeparture())
                            .minus(rotation.aircraft().minimumTurnaround());
                    assertTrue(spare.toMinutes() >= 10, () -> "Too little time before " + flight);
                }
                previous = flight;
            }
        }
    }

    @Test
    void loadsTheSampleAirline() throws IOException, OperationsException {
        Airline airline = new AirlineLoader().load("Fictional Airline", Fixtures.sampleDataFolder());

        assertEquals(15, airline.airports().size());
        assertEquals(12, airline.fleet().size());
        assertEquals(50, airline.schedule().flights().size());
        assertEquals(12, airline.schedule().rotations().size());
        for (Rotation rotation : airline.schedule().rotations()) {
            assertTrue(rotation.path().startsWith("OTP-") && rotation.path().endsWith("-OTP"),
                    () -> rotation + " does not start and end at the base");
        }
    }

    private Airline load() throws IOException, OperationsException {
        return new AirlineLoader().load("Test Air", folder);
    }

    private void write(String fileName, String content) throws IOException {
        Files.writeString(folder.resolve(fileName), content);
    }
}
