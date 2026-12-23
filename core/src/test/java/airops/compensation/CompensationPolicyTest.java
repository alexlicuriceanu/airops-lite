package airops.compensation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.A320;

import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import airops.network.Airport;
import airops.network.CancelledFlight;
import airops.network.Coordinates;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.OperatedFlight;
import airops.network.Region;

/**
 * Checks both policies on flights from an airport at longitude 0 along the equator, with 100 passengers.
 */
class CompensationPolicyTest {

    private static final ZonedDateTime NOON = ZonedDateTime.parse("2027-06-14T12:00Z[UTC]");
    private static final int PASSENGERS = 100;

    private final CompensationPolicy eu261 = new Eu261Policy();
    private final CompensationPolicy usRefund = new UsDotRefundPolicy(450, 20);

    /** 10 degrees are 1,112 km, 20 degrees are 2,224 km and 40 degrees are 4,448 km. */
    @ParameterizedTest
    @CsvSource({
        "10, NON_EU, 179,   0",
        "10, NON_EU, 180, 250",
        "20, NON_EU, 180, 400",
        "40, NON_EU, 179,   0",
        "40, NON_EU, 180, 300",
        "40, NON_EU, 239, 300",
        "40, NON_EU, 240, 600",
        "40, EU,     180, 400"
    })
    void eu261DependsOnDistanceAndDelay(double longitude, Region destination, long delayMinutes, long euros) {
        Flight flight = flight(airport("AAA", "Romania", Region.EU, 0),
                airport("BBB", "Elsewhere", destination, longitude));

        assertEquals(euros * PASSENGERS, eu261.amountOwedEuros(late(flight, delayMinutes, DelayCause.AIRLINE)));
    }

    @ParameterizedTest
    @CsvSource({"AIRLINE, 250", "WEATHER, 0", "AIR_TRAFFIC_CONTROL, 0", "SECURITY, 0"})
    void eu261ExemptsExtraordinaryCircumstances(DelayCause cause, long euros) {
        Flight flight = flight(airport("AAA", "Romania", Region.EU, 0), airport("BBB", "Elsewhere", Region.NON_EU, 10));

        assertEquals(euros * PASSENGERS, eu261.amountOwedEuros(late(flight, 200, cause)));
        assertEquals(euros * PASSENGERS, eu261.amountOwedEuros(cancelled(flight, cause)));
    }

    @ParameterizedTest
    @CsvSource({"EU, NON_EU, 250", "NON_EU, EU, 250", "NON_EU, NON_EU, 0"})
    void eu261CoversFlightsToAndFromTheEu(Region origin, Region destination, long euros) {
        Flight flight = flight(airport("AAA", "Here", origin, 0), airport("BBB", "There", destination, 10));

        assertEquals(euros * PASSENGERS, eu261.amountOwedEuros(late(flight, 200, DelayCause.AIRLINE)));
    }

    @Test
    void eu261OwesTheFullAmountForACancelledLongFlight() {
        Flight flight = flight(airport("AAA", "Romania", Region.EU, 0), airport("BBB", "Elsewhere", Region.NON_EU, 40));

        assertEquals(60_000, eu261.amountOwedEuros(cancelled(flight, DelayCause.AIRLINE)));
    }

    /** A refund for 20 of 100 passengers costs 9,000 euros. */
    @ParameterizedTest
    @CsvSource({
        "Romania,       United States, 359,    0",
        "Romania,       United States, 360, 9000",
        "United States, Romania,       360, 9000",
        "United States, United States, 179,    0",
        "United States, United States, 180, 9000",
        "Romania,       France,        900,    0"
    })
    void usRefundsDependOnCountryAndDelay(String origin, String destination, long delayMinutes, long euros) {
        Flight flight = flight(airport("AAA", origin, Region.NON_EU, 0), airport("BBB", destination, Region.NON_EU, 10));

        assertEquals(euros, usRefund.amountOwedEuros(late(flight, delayMinutes, DelayCause.WEATHER)));
    }

    @Test
    void usRefundsEveryoneOnACancelledFlightWhateverTheCause() {
        Flight flight = flight(airport("AAA", "Romania", Region.EU, 0),
                airport("BBB", "United States", Region.NON_EU, 40));

        assertEquals(45_000, usRefund.amountOwedEuros(cancelled(flight, DelayCause.WEATHER)));
    }

    @ParameterizedTest
    @CsvSource({"-1, 20", "450, -1", "450, 101"})
    void usRefundRefusesImpossibleAssumptions(int fare, int percent) {
        assertThrows(IllegalArgumentException.class, () -> new UsDotRefundPolicy(fare, percent));
    }

    private static Airport airport(String code, String country, Region region, double longitude) {
        return new Airport(code, code, code, country, region, ZoneId.of("UTC"),
                new Coordinates(0, longitude), Duration.ofMinutes(45));
    }

    private static Flight flight(Airport origin, Airport destination) {
        return Flight.builder("T1").route(origin, destination).departingAt(NOON).arrivingAt(NOON.plusHours(5))
                .operatedBy(A320).build();
    }

    private static DisruptedFlight late(Flight flight, long minutes, DelayCause cause) {
        ZonedDateTime departure = flight.scheduledDeparture().plusMinutes(minutes);
        ZonedDateTime arrival = flight.scheduledArrival().plusMinutes(minutes);
        return new DisruptedFlight(new OperatedFlight(flight, departure, arrival, Optional.of(cause)), cause, PASSENGERS);
    }

    private static DisruptedFlight cancelled(Flight flight, DelayCause cause) {
        return new DisruptedFlight(new CancelledFlight(flight, cause), cause, PASSENGERS);
    }
}
