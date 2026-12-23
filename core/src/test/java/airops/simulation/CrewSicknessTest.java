package airops.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.captain;
import static airops.fixtures.Fixtures.firstOfficer;
import static airops.fixtures.Fixtures.flight;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import airops.common.OperationsException;
import airops.common.Repository;
import airops.crew.CabinCrew;
import airops.crew.CrewMember;
import airops.crew.CrewPlan;
import airops.crew.CrewProfile;
import airops.crew.Duty;
import airops.crew.LastDuty;
import airops.crew.Roster;
import airops.fleet.MaintenanceProgram;
import airops.fleet.MaintenanceTracker;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.network.Schedule;

/**
 * Someone falls ill on a day with one flight to Cluj and one back. A reserve needs 90 minutes to be ready at OTP.
 */
class CrewSicknessTest {

    private static final Flight TO_CLUJ = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight FROM_CLUJ = flight("T2", CLJ, "09:40", OTP, "10:40", ATR72);

    private static final CrewMember CAPTAIN = captain("C1", "ATR72");
    private static final CrewMember FIRST_OFFICER = firstOfficer("F1", "ATR72");
    private static final CrewMember CABIN_CREW = cabinCrew("K1");
    private static final List<CrewMember> ON_DUTY = List.of(CAPTAIN, FIRST_OFFICER, CABIN_CREW, cabinCrew("K2"));

    private final List<ReserveCalled> calls = new ArrayList<>();

    @Test
    void aReserveTakesOverTheWholeDuty() throws OperationsException {
        SimulationResult result = simulate(List.of(cabinCrew("K3")), new CrewSickness(at("07:00"), "K1"));

        assertEquals(List.of(30L, 20L), delays(result));
        assertEquals(List.of(new ReserveCalled(at("07:00"), CABIN_CREW, Optional.of(cabinCrew("K3")), TO_CLUJ,
                at("08:30"))), calls);
        assertEquals(List.of("C1 T1 T2 from 07:00", "F1 T1 T2 from 07:00", "K2 T1 T2 from 07:00",
                "K3 T1 T2 from 07:30"), describe(result.duties()));
    }

    @Test
    void theAirlineIsResponsibleForTheDelay() throws OperationsException {
        SimulationResult result = simulate(List.of(cabinCrew("K3")), new CrewSickness(at("07:00"), "K1"));

        FlightOutcome toCluj = result.day().outcomes().iterator().next();
        assertEquals(Optional.of(DelayCause.AIRLINE), ((OperatedFlight) toCluj).cause());
    }

    @Test
    void aReserveCalledEarlyStartsAtTheUsualTime() throws OperationsException {
        SimulationResult result = simulate(List.of(cabinCrew("K3")), new CrewSickness(at("03:00"), "K1"));

        assertEquals(List.of(0L, 0L), delays(result));
        assertEquals("K3 T1 T2 from 07:00", describe(result.duties()).get(3));
    }

    @Test
    void aReserveTravelsToWhereTheCrewMemberFellIll() throws OperationsException {
        // called at 08:30, starts at 09:00, lands in Cluj at 10:00 and is ready at 11:00
        SimulationResult result = simulate(List.of(cabinCrew("K3")), new CrewSickness(at("08:30"), "K1"));

        assertEquals(List.of(0L, 80L), delays(result));
        assertEquals(List.of("C1 T1 T2 from 07:00", "F1 T1 T2 from 07:00", "K1 T1 from 07:00", "K2 T1 T2 from 07:00",
                "K3 T2 from 09:00"), describe(result.duties()));
    }

    @Test
    void withoutAReserveSomeoneOnADayOffIsCalled() throws OperationsException {
        // ready eight hours after the call
        SimulationResult result = simulate(List.of(), new CrewSickness(at("07:00"), "K1"));

        assertEquals(List.of(420L, 410L), delays(result));
        assertEquals(Optional.empty(), calls.get(0).replacement());
    }

    @Test
    void onlySomeoneWhoMayDoTheWorkIsCalled() throws OperationsException {
        CrewMember tired = new CabinCrew(new CrewProfile("K8", "Tired", OTP, OTP,
                new LastDuty(at("01:00"), Duration.ofHours(8))));

        simulate(List.of(firstOfficer("F2", "ATR72"), captain("C2", "A320"), tired, cabinCrew("K3")),
                new CrewSickness(at("07:00"), "C1"), new CrewSickness(at("07:00"), "K1"));

        assertEquals(List.of(Optional.empty(), Optional.of(cabinCrew("K3"))), replacements());
    }

    @Test
    void aCaptainReplacesAFirstOfficerOnlyWhenNoOneElseCan() throws OperationsException {
        CrewMember captain = captain("C2", "ATR72");
        CrewMember firstOfficer = firstOfficer("F2", "ATR72");

        simulate(List.of(captain, captain("C3", "ATR72"), firstOfficer), new CrewSickness(at("05:00"), "F1"));
        simulate(List.of(captain, captain("C3", "ATR72")), new CrewSickness(at("05:00"), "F1"));

        assertEquals(List.of(Optional.of(firstOfficer), Optional.of(captain)), replacements());
    }

    @Test
    void aSickReserveIsNotCalled() throws OperationsException {
        simulate(List.of(cabinCrew("K3")), new CrewSickness(at("04:00"), "K3"), new CrewSickness(at("05:00"), "K1"));

        assertEquals(List.of(Optional.empty()), replacements());
    }

    @Test
    void theFlightWaitsForTheLastOfTwoReplacements() throws OperationsException {
        SimulationResult result = simulate(List.of(cabinCrew("K3"), cabinCrew("K4")),
                new CrewSickness(at("07:00"), "K1"), new CrewSickness(at("07:10"), "K2"));

        assertEquals(List.of(40L, 30L), delays(result));
    }

    @Test
    void sicknessAfterTheLastDepartureChangesNothing() throws OperationsException {
        SimulationResult result = simulate(List.of(cabinCrew("K3")), new CrewSickness(at("10:00"), "K1"));

        assertEquals(List.of(0L, 0L), delays(result));
        assertEquals(List.of(), calls);
        assertEquals(4, result.duties().size());
    }

    private SimulationResult simulate(List<CrewMember> reserves, Disruption... sickness) throws OperationsException {
        Schedule schedule = Schedule.of(List.of(TO_CLUJ, FROM_CLUJ));
        Repository<String, CrewMember> crew = new Repository<>("crew member");
        crew.addAll(ON_DUTY);
        crew.addAll(reserves);
        List<Duty> duties = new ArrayList<>();
        for (CrewMember member : ON_DUTY) {
            duties.add(new Duty(member, List.of(TO_CLUJ, FROM_CLUJ)));
        }

        EventBus bus = new EventBus();
        bus.subscribe(ReserveCalled.class, calls::add);
        return new SimulationEngine(schedule, new MaintenanceTracker(MaintenanceProgram.STANDARD, List.of()),
                new CrewPlan(crew, Roster.of(schedule, duties)), bus)
                .run(new Scenario("test", List.of(sickness)));
    }

    private List<Optional<CrewMember>> replacements() {
        List<Optional<CrewMember>> replacements = new ArrayList<>();
        for (ReserveCalled call : calls) {
            replacements.add(call.replacement());
        }
        return replacements;
    }

    private static List<Long> delays(SimulationResult result) {
        List<Long> minutes = new ArrayList<>();
        for (FlightOutcome outcome : result.day().outcomes()) {
            minutes.add(((OperatedFlight) outcome).arrivalDelay().toMinutes());
        }
        return minutes;
    }

    private static List<String> describe(List<Duty> duties) {
        List<String> descriptions = new ArrayList<>();
        for (Duty duty : duties) {
            StringBuilder text = new StringBuilder(duty.crewMember().id());
            for (Flight flight : duty.flights()) {
                text.append(' ').append(flight.number());
            }
            text.append(" from ").append(duty.reportTime().atZone(OTP.zone()).toLocalTime());
            descriptions.add(text.toString());
        }
        descriptions.sort(null);
        return descriptions;
    }

    /** A time in Bucharest on the day of the test flights. */
    private static Instant at(String time) {
        return Instant.parse("2027-06-14T" + time + ":00Z").minus(Duration.ofHours(3));
    }
}
