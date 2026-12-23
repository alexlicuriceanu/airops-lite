package airops.crew;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.captain;
import static airops.fixtures.Fixtures.firstOfficer;
import static airops.fixtures.Fixtures.flight;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import airops.common.DuplicateEntityException;
import airops.common.IncompleteCrewException;
import airops.common.OperationsException;
import airops.common.Repository;
import airops.common.TypeRatingException;
import airops.fleet.AircraftFactory;
import airops.network.Flight;
import airops.network.Schedule;

class RosterTest {

    private static final List<Flight> FLIGHTS = List.of(
            flight("T1", OTP, "08:00", CLJ, "09:00", ATR72),
            flight("T2", CLJ, "09:40", OTP, "10:40", ATR72));

    private Schedule schedule;

    @BeforeEach
    void createSchedule() throws OperationsException {
        schedule = Schedule.of(FLIGHTS);
    }

    @Test
    void findsTheDutyOfACrewMember() throws OperationsException {
        Roster roster = rosterOf(captain("C1", "ATR72"), firstOfficer("F1", "ATR72"), cabinCrew("K1"), cabinCrew("K2"));

        assertEquals(4, roster.duties().size());
        assertEquals(FLIGHTS, roster.findDuty("C1").orElseThrow().flights());
        assertEquals(Optional.empty(), roster.findDuty("C9"));
        assertThrows(UnsupportedOperationException.class, () -> roster.duties().clear());
    }

    @Test
    void refusesAnIllegalDuty() {
        assertThrows(TypeRatingException.class, () -> rosterOf(captain("C1", "A320")));
    }

    @Test
    void refusesTwoDutiesForOnePerson() {
        assertThrows(DuplicateEntityException.class, () -> rosterOf(cabinCrew("K1"), cabinCrew("K1")));
    }

    @Test
    void refusesAFlightWithTooFewCabinCrew() {
        IncompleteCrewException e = assertThrows(IncompleteCrewException.class,
                () -> rosterOf(captain("C1", "ATR72"), firstOfficer("F1", "ATR72"), cabinCrew("K1")));

        assertEquals("Flight T1 has 2 pilots (1 of them captains) and 1 cabin crew, "
                + "but needs 2 pilots (1 of them captains) and 2 cabin crew", e.getMessage());
    }

    @Test
    void refusesAFlightWithoutACaptain() {
        assertThrows(IncompleteCrewException.class, () -> rosterOf(firstOfficer("F1", "ATR72"),
                firstOfficer("F2", "ATR72"), cabinCrew("K1"), cabinCrew("K2")));
    }

    @Test
    void refusesAFlightWithoutAnyCrew() {
        assertThrows(IncompleteCrewException.class, () -> rosterOf());
    }

    @Test
    void twoCaptainsMayFlyTogether() throws OperationsException {
        assertEquals(4, rosterOf(captain("C1", "ATR72"), captain("C2", "ATR72"), cabinCrew("K1"), cabinCrew("K2"))
                .duties().size());
    }

    @ParameterizedTest
    @CsvSource({"ATR72, 2", "A320, 4", "B737, 4", "A330, 6", "B787, 6"})
    void largerAircraftNeedMoreCabinCrew(String type, int cabinCrew) {
        assertEquals(new CrewComplement(1, 2, cabinCrew),
                CrewComplement.minimumFor(new AircraftFactory().create(type, "YR-TSX")));
    }

    @Test
    void whoeverHasNoDutyIsInReserve() throws OperationsException {
        CrewMember[] onDuty = {captain("C1", "ATR72"), firstOfficer("F1", "ATR72"), cabinCrew("K1"), cabinCrew("K2")};
        Repository<String, CrewMember> crew = new Repository<>("crew member");
        crew.addAll(List.of(onDuty));
        crew.add(cabinCrew("K3"));

        CrewPlan plan = new CrewPlan(crew, rosterOf(onDuty));

        assertEquals(List.of(cabinCrew("K3")), plan.reserves());
        assertTrue(plan.findCrewMember("K3").isPresent());
        assertTrue(plan.findCrewMember("K4").isEmpty());
    }

    /** Everyone works on both flights. */
    private Roster rosterOf(CrewMember... crew) throws OperationsException {
        List<Duty> duties = new ArrayList<>();
        for (CrewMember member : crew) {
            duties.add(new Duty(member, FLIGHTS));
        }
        return Roster.of(schedule, duties);
    }
}
