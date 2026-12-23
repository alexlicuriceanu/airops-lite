package ro.upb.pushback.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static ro.upb.pushback.fixtures.Fixtures.A320;
import static ro.upb.pushback.fixtures.Fixtures.CLJ;
import static ro.upb.pushback.fixtures.Fixtures.ATR72;
import static ro.upb.pushback.fixtures.Fixtures.JFK;
import static ro.upb.pushback.fixtures.Fixtures.LHR;
import static ro.upb.pushback.fixtures.Fixtures.OTP;
import static ro.upb.pushback.fixtures.Fixtures.flight;

import java.time.Duration;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import ro.upb.pushback.fixtures.Fixtures;

class FlightTest {

    private static final ZonedDateTime NOON = ZonedDateTime.parse("2027-06-14T12:00+03:00[Europe/Bucharest]");

    /** One degree on the equator is about 111.195 km, so the limits fall at 13.49 and 31.48 degrees. */
    @ParameterizedTest
    @CsvSource({
        "13.48, ShortHaul,  NON_EU, 250",
        "13.50, MediumHaul, NON_EU, 400",
        "31.47, MediumHaul, NON_EU, 400",
        "31.49, LongHaul,   NON_EU, 600",
        "13.48, ShortHaul,  EU,     250",
        "31.49, LongHaul,   EU,     400"
    })
    void distanceDecidesTheHaulClass(double longitude, String expectedClass, Region destinationRegion,
                                     int expectedAmount) {
        Airport origin = Fixtures.onEquator("AAA", Region.EU, 0);
        Airport destination = Fixtures.onEquator("BBB", destinationRegion, longitude);

        Flight flight = flight("T1", origin, "08:00", destination, "14:00", A320);

        assertEquals(expectedClass, flight.getClass().getSimpleName());
        assertEquals(expectedAmount, flight.eu261AmountEuros());
    }

    @Test
    void blockTimeAccountsForTimeZones() {
        assertEquals(Duration.ofHours(3), flight("T1", OTP, "06:00", LHR, "07:00", A320).blockTime());
        assertEquals(Duration.ofHours(10), flight("T2", OTP, "09:00", JFK, "12:00", A320).blockTime());
    }

    @Test
    void exposesItsDetails() {
        Flight flight = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);

        assertEquals("T1", flight.number());
        assertEquals(OTP, flight.origin());
        assertEquals(CLJ, flight.destination());
        assertEquals(ATR72, flight.aircraft());
        assertEquals("T1 OTP-CLJ", flight.toString());
    }

    @Test
    void flightsAreEqualByNumber() {
        Flight first = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
        Flight second = flight("T1", OTP, "10:00", CLJ, "11:00", ATR72);

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void refusesAnArrivalThatIsNotAfterTheDeparture() {
        Flight.Builder builder = Flight.builder("T1").route(OTP, CLJ).operatedBy(ATR72)
                .departingAt(NOON).arrivingAt(NOON);

        assertThrows(IllegalArgumentException.class, builder::build);
    }

    @Test
    void namesTheMissingDetail() {
        Flight.Builder builder = Flight.builder("T1");
        assertMissing("route", builder);
        assertMissing("departure time", builder.route(OTP, CLJ));
        assertMissing("arrival time", builder.departingAt(NOON));
        assertMissing("aircraft", builder.arrivingAt(NOON.plusHours(1)));
    }

    private static void assertMissing(String detail, Flight.Builder builder) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, builder::build);
        assertEquals("Flight T1 has no " + detail, e.getMessage());
    }
}
