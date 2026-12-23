package ro.upb.pushback.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ro.upb.pushback.fixtures.Fixtures.CLJ;
import static ro.upb.pushback.fixtures.Fixtures.LHR;
import static ro.upb.pushback.fixtures.Fixtures.OTP;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import ro.upb.pushback.fixtures.Fixtures;

class AirportAndRouteTest {

    private static final double QUARTER_OF_THE_EQUATOR_KM = Math.PI * 6_371 / 2;

    @Test
    void distanceFollowsTheGreatCircle() {
        Coordinates origin = new Coordinates(0, 0);

        assertEquals(QUARTER_OF_THE_EQUATOR_KM, origin.distanceKmTo(new Coordinates(0, 90)), 0.001);
        assertEquals(QUARTER_OF_THE_EQUATOR_KM, origin.distanceKmTo(new Coordinates(90, 0)), 0.001);
        assertEquals(2 * QUARTER_OF_THE_EQUATOR_KM, origin.distanceKmTo(new Coordinates(0, 180)), 0.001);
        assertEquals(0, origin.distanceKmTo(origin), 0.001);
    }

    @Test
    void distanceCrossesTheDateLineTheShortWay() {
        double distance = new Coordinates(0, 179).distanceKmTo(new Coordinates(0, -179));

        assertEquals(2 * QUARTER_OF_THE_EQUATOR_KM / 90, distance, 0.001);
    }

    @Test
    void distanceIsTheSameInBothDirections() {
        assertEquals(new Route(OTP, LHR).distanceKm(), new Route(LHR, OTP).distanceKm(), 0.001);
    }

    @ParameterizedTest
    @CsvSource({"91, 0", "-91, 0", "0, 181", "0, -181", "NaN, 0"})
    void refusesCoordinatesOutsideTheEarth(double latitude, double longitude) {
        assertThrows(IllegalArgumentException.class, () -> new Coordinates(latitude, longitude));
    }

    @ParameterizedTest
    @ValueSource(strings = {"otp", "OT", "OTPX", "O1P", ""})
    void refusesInvalidAirportCodes(String code) {
        assertThrows(IllegalArgumentException.class, () -> Fixtures.airport(code, Region.EU, "UTC", 0, 0));
    }

    @Test
    void refusesANegativeConnectionTime() {
        Duration negative = Duration.ofMinutes(-1);

        assertThrows(IllegalArgumentException.class, () -> new Airport("OTP", "Otopeni", "Bucharest", "Romania",
                Region.EU, OTP.zone(), OTP.coordinates(), negative));
    }

    @Test
    void routeKnowsWhetherItStaysInTheEu() {
        assertTrue(new Route(OTP, CLJ).isWithinEu());
        assertFalse(new Route(OTP, LHR).isWithinEu());
        assertFalse(new Route(LHR, OTP).isWithinEu());
    }

    @Test
    void routeNeedsTwoDifferentAirports() {
        assertThrows(IllegalArgumentException.class, () -> new Route(OTP, OTP));
    }
}
