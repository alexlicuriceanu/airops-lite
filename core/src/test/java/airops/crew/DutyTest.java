package airops.crew;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.flight;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import airops.network.Flight;

class DutyTest {

    private static final Flight TO_CLUJ = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight FROM_CLUJ = flight("T2", CLJ, "09:40", OTP, "10:40", ATR72);

    @Test
    void startsAnHourBeforeTheFirstFlight() {
        Duty duty = new Duty(cabinCrew("K1"), List.of(FROM_CLUJ, TO_CLUJ));

        assertEquals(List.of(TO_CLUJ, FROM_CLUJ), duty.flights());
        assertEquals(Instant.parse("2027-06-14T04:00:00Z"), duty.reportTime());
        assertEquals(Duration.ofMinutes(220), duty.plannedLength());
        assertEquals(Duration.ofHours(13), duty.maximumLength());
    }

    @Test
    void needsAFlight() {
        assertThrows(IllegalArgumentException.class, () -> new Duty(cabinCrew("K1"), List.of()));
    }

    @Test
    void theLastDutyCannotBeNegative() {
        assertThrows(IllegalArgumentException.class, () -> new LastDuty(Instant.EPOCH, Duration.ofMinutes(-1)));
    }

    /** Values from table 2 of ORO.FTL.205. */
    @ParameterizedTest
    @CsvSource({
        "00:00, 1, PT11H",
        "04:59, 2, PT11H",
        "05:00, 2, PT12H",
        "05:59, 2, PT12H45M",
        "06:00, 1, PT13H",
        "06:00, 3, PT12H30M",
        "13:29, 4, PT12H",
        "13:30, 2, PT12H45M",
        "15:00, 2, PT12H",
        "16:59, 3, PT10H45M",
        "17:00, 2, PT11H",
        "23:59, 6, PT9H",
        "06:00, 10, PT9H",
        "17:00, 10, PT9H"
    })
    void theLimitDependsOnTheStartAndTheNumberOfFlights(LocalTime start, int flights, Duration expected) {
        assertEquals(expected, DutyLimits.maximumFlightDutyPeriod(start, flights));
    }
}
