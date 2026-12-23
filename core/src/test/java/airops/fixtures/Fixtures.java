package airops.fixtures;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

import airops.crew.CabinCrew;
import airops.crew.Captain;
import airops.crew.CrewProfile;
import airops.crew.FirstOfficer;
import airops.crew.LastDuty;
import airops.fleet.Aircraft;
import airops.fleet.AircraftFactory;
import airops.network.Airport;
import airops.network.Coordinates;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.OperatedFlight;
import airops.network.Region;

/**
 * Small, hand-checked objects shared by the tests.
 */
public final class Fixtures {

    public static final Airport OTP = airport("OTP", Region.EU, "Europe/Bucharest", 44.5722, 26.1022);
    public static final Airport CLJ = airport("CLJ", Region.EU, "Europe/Bucharest", 46.7852, 23.6862);
    public static final Airport LHR = airport("LHR", Region.NON_EU, "Europe/London", 51.4706, -0.4619);
    public static final Airport JFK = airport("JFK", Region.NON_EU, "America/New_York", 40.6399, -73.7787);

    public static final Aircraft ATR72 = new AircraftFactory().create("ATR72", "YR-TSA");
    public static final Aircraft A320 = new AircraftFactory().create("A320", "YR-TSB");

    private Fixtures() {
        // constants and helpers only
    }

    /**
     * An airport on the equator, where one degree of longitude is about 111.19 km.
     */
    public static Airport onEquator(String code, Region region, double longitude) {
        return airport(code, region, "UTC", 0, longitude);
    }

    public static Airport airport(String code, Region region, String zone, double latitude, double longitude) {
        return new Airport(code, code + " Airport", code + " City", "Country", region, ZoneId.of(zone),
                new Coordinates(latitude, longitude), Duration.ofMinutes(45));
    }

    /**
     * A flight on 14 June 2027, with times such as "08:00" in the local time of each airport.
     */
    public static Flight flight(String number, Airport origin, String departure,
                                Airport destination, String arrival, Aircraft aircraft) {
        return Flight.builder(number)
                .route(origin, destination)
                .departingAt(LocalDateTime.parse("2027-06-14T" + departure).atZone(origin.zone()))
                .arrivingAt(LocalDateTime.parse("2027-06-14T" + arrival).atZone(destination.zone()))
                .operatedBy(aircraft)
                .build();
    }

    /**
     * A flight that took place on 14 June 2027, with actual times such as "08:20" in the local time of each airport.
     *
     * @param cause the delay cause, or null if the flight was not late
     */
    public static OperatedFlight operated(Flight flight, String departure, String arrival, DelayCause cause) {
        return new OperatedFlight(flight,
                LocalDateTime.parse("2027-06-14T" + departure).atZone(flight.origin().zone()),
                LocalDateTime.parse("2027-06-14T" + arrival).atZone(flight.destination().zone()),
                Optional.ofNullable(cause));
    }

    /**
     * A captain based at OTP who has rested since noon on the day before.
     */
    public static Captain captain(String id, String... typeRatings) {
        return new Captain(rested(id), Set.of(typeRatings));
    }

    public static FirstOfficer firstOfficer(String id, String... typeRatings) {
        return new FirstOfficer(rested(id), Set.of(typeRatings));
    }

    public static CabinCrew cabinCrew(String id) {
        return new CabinCrew(rested(id));
    }

    private static CrewProfile rested(String id) {
        return new CrewProfile(id, "Name " + id, OTP, OTP,
                new LastDuty(Instant.parse("2027-06-13T09:00:00Z"), Duration.ofHours(8)));
    }

    /**
     * The folder with the sample airline, whether tests start in the module or in the project folder.
     */
    public static Path sampleDataFolder() {
        Path inProject = Path.of("data");
        return Files.isDirectory(inProject) ? inProject : Path.of("..", "data");
    }
}
