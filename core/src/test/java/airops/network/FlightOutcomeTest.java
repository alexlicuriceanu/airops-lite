package airops.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.flight;
import static airops.fixtures.Fixtures.operated;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import airops.common.DuplicateEntityException;
import airops.common.EntityNotFoundException;
import airops.common.OperationsException;

class FlightOutcomeTest {

    private static final Flight OUT = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight BACK = flight("T2", CLJ, "09:30", OTP, "10:30", ATR72);

    @Test
    void measuresTheArrivalDelayAndTheRealBlockTime() {
        OperatedFlight late = operated(OUT, "08:10", "09:25", DelayCause.WEATHER);

        assertEquals(Duration.ofMinutes(25), late.arrivalDelay());
        assertEquals(Duration.ofMinutes(75), late.actualBlockTime());
        assertEquals("T1", late.id());
    }

    @Test
    void anEarlyArrivalIsNotANegativeDelay() {
        assertEquals(Duration.ZERO, operated(OUT, "07:55", "08:50", null).arrivalDelay());
        assertEquals(Duration.ZERO, operated(OUT, "08:00", "09:00", null).arrivalDelay());
    }

    @Test
    void aCauseIsGivenExactlyWhenTheFlightIsLate() {
        assertThrows(IllegalArgumentException.class, () -> operated(OUT, "08:00", "09:01", null));
        assertThrows(IllegalArgumentException.class, () -> operated(OUT, "08:00", "09:00", DelayCause.AIRLINE));
    }

    @Test
    void refusesAnArrivalThatIsNotAfterTheDeparture() {
        assertThrows(IllegalArgumentException.class, () -> operated(OUT, "08:30", "08:30", null));
    }

    @Test
    void aCancellationAlwaysHasACause() {
        assertEquals(Optional.of(DelayCause.SECURITY), new CancelledFlight(OUT, DelayCause.SECURITY).cause());
        assertThrows(NullPointerException.class, () -> new CancelledFlight(OUT, null));
    }

    @Test
    void aDayKeepsTheOrderOfTheSchedule() throws OperationsException {
        FlightOutcome out = operated(OUT, "08:00", "09:00", null);
        FlightOutcome back = new CancelledFlight(BACK, DelayCause.WEATHER);

        OperationsDay day = OperationsDay.of(Schedule.of(List.of(OUT, BACK)), List.of(back, out));

        assertEquals(List.of(out, back), List.copyOf(day.outcomes()));
        assertThrows(UnsupportedOperationException.class, () -> day.outcomes().clear());
    }

    @Test
    void aDayNeedsExactlyOneOutcomePerFlight() throws OperationsException {
        Schedule schedule = Schedule.of(List.of(OUT, BACK));
        FlightOutcome out = operated(OUT, "08:00", "09:00", null);
        FlightOutcome sameFlight = new CancelledFlight(OUT, DelayCause.WEATHER);

        assertEquals("Unknown outcome of flight: T2", assertThrows(EntityNotFoundException.class,
                () -> OperationsDay.of(schedule, List.of(out))).getMessage());
        assertThrows(DuplicateEntityException.class, () -> OperationsDay.of(schedule, List.of(out, sameFlight)));
    }
}
