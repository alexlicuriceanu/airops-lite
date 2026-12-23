package airops.crew;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.JFK;
import static airops.fixtures.Fixtures.LHR;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.captain;
import static airops.fixtures.Fixtures.flight;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import airops.common.CrewLocationException;
import airops.common.DutyLimitExceededException;
import airops.common.InsufficientRestException;
import airops.common.LegalityException;
import airops.common.TypeRatingException;
import airops.fleet.Aircraft;
import airops.fleet.AircraftFactory;
import airops.network.Airport;
import airops.network.Flight;

/**
 * Every rule is checked through the whole chain, so each test also shows that no other rule stops the duty first.
 */
class LegalityRulesTest {

    /** The crew reports at 07:00 in Bucharest, which is 04:00 UTC. */
    private static final Flight TO_CLUJ = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight FROM_CLUJ = flight("T2", CLJ, "09:40", OTP, "10:40", ATR72);
    private static final Aircraft B787 = new AircraftFactory().create("B787", "YR-TSC");

    private final LegalityRule rules = LegalityRules.forPlannedDuty();

    @Test
    void aLegalDutyPassesEveryRule() {
        assertDoesNotThrow(() -> rules.check(new Duty(captain("C1", "ATR72"), List.of(TO_CLUJ, FROM_CLUJ))));
        assertDoesNotThrow(() -> rules.check(new Duty(cabinCrew("K1"), List.of(TO_CLUJ, FROM_CLUJ))));
    }

    @Test
    void aPilotNeedsARatingForEveryAircraft() {
        Flight toLondon = flight("L1", OTP, "12:00", LHR, "13:30", A320);

        TypeRatingException e = assertThrows(TypeRatingException.class,
                () -> rules.check(new Duty(captain("C1", "ATR72"), List.of(TO_CLUJ, FROM_CLUJ, toLondon))));

        assertEquals("Captain Name C1 (C1) has no type rating for flight L1 on YR-TSB (A320)", e.getMessage());
    }

    @Test
    void atHomeTheRestLastsTwelveHours() {
        assertLegal(crewAt(OTP, "2027-06-13T16:00:00Z", 8), TO_CLUJ, FROM_CLUJ);

        InsufficientRestException e = assertThrows(InsufficientRestException.class, () -> rules.check(
                new Duty(crewAt(OTP, "2027-06-13T16:01:00Z", 8), List.of(TO_CLUJ, FROM_CLUJ))));
        assertEquals("Cabin crew Name (K1) has 11 h 59 min of rest before flight T1, but needs 12 h 00 min",
                e.getMessage());
    }

    @Test
    void theRestIsAsLongAsTheDutyBeforeIt() {
        assertLegal(crewAt(OTP, "2027-06-13T15:00:00Z", 13), TO_CLUJ, FROM_CLUJ);
        assertRefused(InsufficientRestException.class, crewAt(OTP, "2027-06-13T15:01:00Z", 13), TO_CLUJ, FROM_CLUJ);
    }

    @Test
    void awayFromHomeTheRestLastsTenHours() {
        // the crew reports in Cluj at 05:40 UTC
        assertLegal(crewAt(CLJ, "2027-06-13T19:40:00Z", 8), FROM_CLUJ);
        assertRefused(InsufficientRestException.class, crewAt(CLJ, "2027-06-13T19:41:00Z", 8), FROM_CLUJ);
    }

    @Test
    void theDutyMustNotExceedTheLimit() {
        // from 07:00, four flights may take 12 hours
        assertLegal(cabinCrew("K1"), fourFlightsUntil("19:00"));

        DutyLimitExceededException e = assertThrows(DutyLimitExceededException.class,
                () -> rules.check(new Duty(cabinCrew("K1"), List.of(fourFlightsUntil("19:01")))));
        assertEquals("Cabin crew Name K1 (K1) would be on duty for 12 h 01 min, but the limit is 12 h 00 min",
                e.getMessage());
    }

    @Test
    void theCrewMustBeWhereTheFlightLeaves() {
        CrewLocationException e = assertThrows(CrewLocationException.class,
                () -> rules.check(new Duty(cabinCrew("K1"), List.of(FROM_CLUJ))));

        assertEquals("Cabin crew Name K1 (K1) is at OTP, but flight T2 leaves from CLJ", e.getMessage());
    }

    @Test
    void theCrewMustReturnToTheHomeBase() {
        CrewLocationException e = assertThrows(CrewLocationException.class,
                () -> rules.check(new Duty(cabinCrew("K1"), List.of(TO_CLUJ))));

        assertEquals("Cabin crew Name K1 (K1) would end the day at CLJ instead of the home base", e.getMessage());
    }

    @Test
    void aLongHaulFlightMayEndElsewhere() {
        assertLegal(cabinCrew("K1"), flight("N1", OTP, "09:00", JFK, "11:30", B787));
    }

    @Test
    void aReserveMayBeSentElsewhere() {
        assertDoesNotThrow(() -> LegalityRules.forReserve().check(new Duty(cabinCrew("K1"), List.of(FROM_CLUJ))));
    }

    @Test
    void theChainStopsAtTheFirstBrokenRule() {
        List<String> checked = new ArrayList<>();
        LegalityRule passes = duty -> checked.add("passes");
        LegalityRule fails = duty -> {
            checked.add("fails");
            throw new TypeRatingException("test");
        };
        LegalityRule chain = passes.andThen(fails).andThen(duty -> checked.add("never reached"));

        assertThrows(TypeRatingException.class, () -> chain.check(new Duty(cabinCrew("K1"), List.of(TO_CLUJ))));

        assertEquals(List.of("passes", "fails"), checked);
    }

    private static Flight[] fourFlightsUntil(String lastArrival) {
        return new Flight[] {TO_CLUJ, FROM_CLUJ, flight("T3", OTP, "12:00", CLJ, "13:00", ATR72),
            flight("T4", CLJ, "18:00", OTP, lastArrival, ATR72)};
    }

    private static CrewMember crewAt(Airport location, String lastDutyEnd, long lastDutyHours) {
        return new CabinCrew(new CrewProfile("K1", "Name", OTP, location,
                new LastDuty(Instant.parse(lastDutyEnd), Duration.ofHours(lastDutyHours))));
    }

    private void assertLegal(CrewMember crewMember, Flight... flights) {
        assertDoesNotThrow(() -> rules.check(new Duty(crewMember, List.of(flights))));
    }

    private void assertRefused(Class<? extends LegalityException> expected, CrewMember crewMember, Flight... flights) {
        assertThrows(expected, () -> rules.check(new Duty(crewMember, List.of(flights))));
    }
}
