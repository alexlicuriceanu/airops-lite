package ro.upb.pushback.network;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ro.upb.pushback.fixtures.Fixtures.A320;
import static ro.upb.pushback.fixtures.Fixtures.CLJ;
import static ro.upb.pushback.fixtures.Fixtures.ATR72;
import static ro.upb.pushback.fixtures.Fixtures.LHR;
import static ro.upb.pushback.fixtures.Fixtures.OTP;
import static ro.upb.pushback.fixtures.Fixtures.flight;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import ro.upb.pushback.common.DisconnectedRotationException;
import ro.upb.pushback.common.DuplicateEntityException;
import ro.upb.pushback.common.OperationsException;
import ro.upb.pushback.common.TurnaroundTooShortException;

class ScheduleTest {

    private static final Flight OUT = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight BACK = flight("T2", CLJ, "09:30", OTP, "10:30", ATR72);
    private static final Flight LONDON = flight("T3", OTP, "07:00", LHR, "08:30", A320);

    @Test
    void ordersARotationByDeparture() throws OperationsException {
        Rotation rotation = Rotation.of(ATR72, List.of(BACK, OUT));

        assertEquals(List.of(OUT, BACK), rotation.flights());
        assertEquals("OTP-CLJ-OTP", rotation.path());
        assertEquals("YR-TSA (ATR72) OTP-CLJ-OTP", rotation.toString());
    }

    @Test
    void acceptsExactlyTheMinimumTurnaround() {
        // T2 leaves 30 minutes after T1 lands, which is the minimum of a turboprop
        assertDoesNotThrow(() -> Rotation.of(ATR72, List.of(OUT, BACK)));
    }

    @Test
    void refusesATurnaroundOneMinuteTooShort() {
        Flight tooEarly = flight("T2", CLJ, "09:29", OTP, "10:29", ATR72);

        TurnaroundTooShortException e = assertThrows(TurnaroundTooShortException.class,
                () -> Rotation.of(ATR72, List.of(OUT, tooEarly)));

        assertEquals("T2", e.flightNumber());
        assertEquals(Duration.ofMinutes(29), e.available());
        assertEquals(Duration.ofMinutes(30), e.required());
        assertEquals("Aircraft YR-TSA has 29 min on the ground before flight T2, but needs 30 min", e.getMessage());
    }

    @Test
    void theMinimumTurnaroundDependsOnTheAircraft() {
        Flight out = flight("T1", OTP, "08:00", CLJ, "09:00", A320);
        Flight back = flight("T2", CLJ, "09:30", OTP, "10:30", A320);

        assertThrows(TurnaroundTooShortException.class, () -> Rotation.of(A320, List.of(out, back)));
    }

    @Test
    void refusesOverlappingFlights() {
        Flight overlapping = flight("T2", CLJ, "08:30", OTP, "09:30", ATR72);

        TurnaroundTooShortException e = assertThrows(TurnaroundTooShortException.class,
                () -> Rotation.of(ATR72, List.of(OUT, overlapping)));

        assertTrue(e.available().isNegative());
    }

    @Test
    void refusesAFlightFromTheWrongAirport() {
        Flight fromElsewhere = flight("T2", OTP, "12:00", CLJ, "13:00", ATR72);

        DisconnectedRotationException e = assertThrows(DisconnectedRotationException.class,
                () -> Rotation.of(ATR72, List.of(OUT, fromElsewhere)));

        assertEquals("Aircraft YR-TSA is at CLJ, but flight T2 leaves from OTP", e.getMessage());
    }

    @Test
    void aRotationNeedsFlightsOfItsOwnAircraft() {
        assertThrows(IllegalArgumentException.class, () -> Rotation.of(ATR72, List.of()));
        assertThrows(IllegalArgumentException.class, () -> Rotation.of(ATR72, List.of(LONDON)));
    }

    @Test
    void groupsFlightsIntoOneRotationPerAircraft() throws OperationsException {
        Schedule schedule = Schedule.of(List.of(BACK, OUT, LONDON));

        assertEquals(List.of(LONDON, OUT, BACK), List.copyOf(schedule.flights()));
        assertEquals(List.of("OTP-CLJ-OTP", "OTP-LHR"),
                schedule.rotations().stream().map(Rotation::path).toList());
        assertEquals("OTP-LHR", schedule.findRotation("YR-TSB").orElseThrow().path());
        assertTrue(schedule.findRotation("YR-XXX").isEmpty());
        assertEquals(LONDON, schedule.findFlight("T3").orElseThrow());
    }

    @Test
    void ordersSimultaneousDeparturesByNumber() throws OperationsException {
        Flight sameTime = flight("T0", OTP, "08:00", LHR, "09:30", A320);

        assertEquals(List.of(sameTime, OUT), List.copyOf(Schedule.of(List.of(OUT, sameTime)).flights()));
    }

    @Test
    void refusesTwoFlightsWithTheSameNumber() {
        Flight sameNumber = flight("T1", OTP, "07:00", LHR, "08:30", A320);

        assertThrows(DuplicateEntityException.class, () -> Schedule.of(List.of(OUT, sameNumber)));
    }

    @Test
    void aScheduleCannotBeChangedFromOutside() throws OperationsException {
        Schedule schedule = Schedule.of(List.of(OUT, BACK));
        Rotation rotation = schedule.findRotation("YR-TSA").orElseThrow();

        assertThrows(UnsupportedOperationException.class, () -> schedule.flights().clear());
        assertThrows(UnsupportedOperationException.class, () -> schedule.rotations().clear());
        assertThrows(UnsupportedOperationException.class, () -> rotation.flights().clear());
    }

    @Test
    void anEmptyScheduleHasNoRotations() throws OperationsException {
        assertTrue(Schedule.of(List.of()).rotations().isEmpty());
    }
}
