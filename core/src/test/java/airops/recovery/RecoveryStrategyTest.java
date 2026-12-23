package airops.recovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.LHR;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.captain;
import static airops.fixtures.Fixtures.firstOfficer;
import static airops.fixtures.Fixtures.flight;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import airops.common.OperationsException;
import airops.common.Repository;
import airops.crew.CrewMember;
import airops.crew.CrewPlan;
import airops.crew.Duty;
import airops.crew.Roster;
import airops.fleet.Aircraft;
import airops.fleet.AircraftFactory;
import airops.fleet.MaintenanceProgram;
import airops.fleet.MaintenanceTracker;
import airops.network.Flight;
import airops.network.Schedule;
import airops.simulation.CrewSickness;
import airops.simulation.Disruption;
import airops.simulation.EventBus;
import airops.simulation.OperationsPlan;
import airops.simulation.Scenario;
import airops.simulation.SimulationEngine;
import airops.simulation.TechnicalFault;

/**
 * Asks each strategy what it proposes on a small day. Two turboprops fly to Cluj and back, the first one twice, and
 * an A320 flies to London and back. Each round trip has its own crew.
 */
class RecoveryStrategyTest {

    private static final Aircraft SECOND_ATR72 = new AircraftFactory().create("ATR72", "YR-TSD");

    private static final Flight T1 = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight T2 = flight("T2", CLJ, "09:40", OTP, "10:40", ATR72);
    private static final Flight T3 = flight("T3", OTP, "12:00", CLJ, "13:00", ATR72);
    private static final Flight T4 = flight("T4", CLJ, "13:40", OTP, "14:40", ATR72);
    private static final Flight U1 = flight("U1", OTP, "13:00", CLJ, "14:00", SECOND_ATR72);
    private static final Flight U2 = flight("U2", CLJ, "14:40", OTP, "15:40", SECOND_ATR72);
    private static final Flight L1 = flight("L1", OTP, "08:00", LHR, "09:30", A320);
    private static final Flight L2 = flight("L2", LHR, "10:30", OTP, "15:30", A320);

    private static final Disruption LONG_REPAIR = new TechnicalFault(at("11:00"), "YR-TSA", Duration.ofHours(4));

    /** Flights besides the usual ones, with their own crew. */
    private final List<Flight> eveningFlights = new ArrayList<>();
    private final List<CrewMember> reservePilots = new ArrayList<>();

    @Test
    void anAircraftThatIsFreeUntilTheEveningTakesOver() throws OperationsException {
        addEveningAircraft("ATR72");

        assertEquals(List.of("YR-TSE takes over T3 OTP-CLJ, T4 CLJ-OTP from YR-TSA"),
                propose(new TakeOverStrategy(flight -> 50), "11:00", LONG_REPAIR));
    }

    @Test
    void anAircraftTakesOverARoundTripBeforeItsOwnFlights() throws OperationsException {
        // the second turboprop is free until U1 at 13:00, but not while T3 and T4 are planned
        assertEquals(List.of("YR-TSD takes over T1 OTP-CLJ, T2 CLJ-OTP from YR-TSA"),
                propose(new TakeOverStrategy(flight -> 50), "07:00",
                        new TechnicalFault(at("07:00"), "YR-TSA", Duration.ofHours(8))));
    }

    @Test
    void withoutSpareTimeNoAircraftTakesOver() throws OperationsException {
        assertEquals(List.of(), propose(new TakeOverStrategy(flight -> 50), "11:00", LONG_REPAIR));
    }

    @Test
    void everyPassengerNeedsASeat() throws OperationsException {
        addEveningAircraft("ATR72");

        assertEquals(List.of(), propose(new TakeOverStrategy(flight -> 71), "07:00",
                new TechnicalFault(at("07:00"), "YR-TSB", Duration.ofHours(4))));
    }

    @Test
    void aLargerAircraftNeedsMoreCabinCrewThanThereIs() throws OperationsException {
        addEveningAircraft("A320");

        assertEquals(List.of(), propose(new TakeOverStrategy(flight -> 50), "11:00", LONG_REPAIR));
    }

    @Test
    void anotherTypeNeedsOtherPilots() throws OperationsException {
        addEveningAircraft("B737");
        Disruption fault = new TechnicalFault(at("06:00"), "YR-TSB", Duration.ofHours(6));

        assertEquals(List.of(), propose(new TakeOverStrategy(flight -> 100), "06:00", fault));

        reservePilots.add(captain("R2", "B737"));
        assertEquals(List.of(), propose(new TakeOverStrategy(flight -> 100), "06:00", fault),
                "one pilot is not enough");

        reservePilots.add(firstOfficer("R3", "B737"));
        assertEquals(List.of("YR-TSE takes over L1 OTP-LHR, L2 LHR-OTP from YR-TSB, "
                + "Captain Name R2 (R2) takes over from Captain Name L-C (L-C) at L1, "
                + "First officer Name R3 (R3) takes over from First officer Name L-F (L-F) at L1"),
                propose(new TakeOverStrategy(flight -> 100), "06:00", fault));
    }

    @Test
    void aPilotWhoStandsInForASickColleagueIsNotReplacedAgain() throws OperationsException {
        addEveningAircraft("B737");
        reservePilots.add(captain("R2", "A320"));
        reservePilots.add(captain("R3", "B737"));
        reservePilots.add(captain("R4", "B737"));

        assertEquals(List.of(), propose(new TakeOverStrategy(flight -> 100), "06:00",
                new CrewSickness(at("06:00"), "L-C"),
                new TechnicalFault(at("06:00"), "YR-TSB", Duration.ofHours(6))));
    }

    @Test
    void aLateAircraftChangesPlacesWithOneOfTheSameType() throws OperationsException {
        assertEquals(List.of("swap YR-TSA (from T3) with YR-TSD (from U1)"),
                propose(new SwapStrategy(), "11:00", LONG_REPAIR));
    }

    @Test
    void anAircraftCannotTakeOverFlightsFromBeforeItsLastOne() throws OperationsException {
        // at 12:30 the first aircraft is on its way and still has to fly T4, which is planned after U1
        Disruption lateFault = new TechnicalFault(at("12:30"), "YR-TSD", Duration.ofHours(4));

        assertEquals(List.of(), propose(new SwapStrategy(), "12:30", lateFault));
    }

    @Test
    void aShortDelayIsNotWorthASwap() throws OperationsException {
        assertEquals(List.of(), propose(new SwapStrategy(), "11:00",
                new TechnicalFault(at("11:00"), "YR-TSA", Duration.ofMinutes(80))));
    }

    @Test
    void aRoundTripIsCancelledIfALaterFlightIsVeryLate() throws OperationsException {
        assertEquals(List.of("cancel T3 OTP-CLJ, cancel T4 CLJ-OTP"),
                propose(new CancelRoundTripStrategy(), "11:00", LONG_REPAIR));
        assertEquals(List.of("cancel T1 OTP-CLJ, cancel T2 CLJ-OTP", "cancel T3 OTP-CLJ, cancel T4 CLJ-OTP"),
                propose(new CancelRoundTripStrategy(), "07:00",
                        new TechnicalFault(at("07:00"), "YR-TSA", Duration.ofHours(8))));
    }

    @Test
    void aFlightThatIsAboutToLeaveCannotBeCancelled() throws OperationsException {
        // T1 leaves at 08:10, less than 30 minutes after the decision
        assertEquals(List.of("cancel T3 OTP-CLJ, cancel T4 CLJ-OTP"),
                propose(new CancelRoundTripStrategy(), "07:50",
                        new TechnicalFault(at("07:50"), "YR-TSA", Duration.ofMinutes(20)),
                        new TechnicalFault(at("07:50"), "YR-TSA", Duration.ofMinutes(20)),
                        new TechnicalFault(at("08:20"), "YR-TSA", Duration.ofHours(5))));
    }

    @Test
    void crewWhoWouldWorkTooLongAreRelieved() throws OperationsException {
        // the repair ends at 19:00, so the crew to London would work from 07:00 until 24:00 or later
        List<String> proposals = propose(new ReserveCrewStrategy(), "07:00",
                new TechnicalFault(at("07:00"), "YR-TSB", Duration.ofHours(12)));

        assertEquals(List.of("Cabin crew Name R1 (R1) takes over from Cabin crew Name L-K1 (L-K1) at L1",
                "Cabin crew Name R1 (R1) takes over from Cabin crew Name L-K2 (L-K2) at L1",
                "Cabin crew Name R1 (R1) takes over from Cabin crew Name L-K3 (L-K3) at L1",
                "Cabin crew Name R1 (R1) takes over from Cabin crew Name L-K4 (L-K4) at L1"), proposals);
    }

    @Test
    void someoneWhoIsSickIsNotAskedToHelp() throws OperationsException {
        assertEquals(List.of(), propose(new ReserveCrewStrategy(), "07:00",
                new CrewSickness(at("07:00"), "R1"),
                new TechnicalFault(at("07:00"), "YR-TSB", Duration.ofHours(12))));
    }

    @Test
    void aReserveWhoReplacesSomeoneElseIsNotAskedToHelp() throws OperationsException {
        assertEquals(List.of(), propose(new ReserveCrewStrategy(), "07:00",
                new CrewSickness(at("07:00"), "L-K1"),
                new TechnicalFault(at("07:00"), "YR-TSB", Duration.ofHours(12))));
    }

    @Test
    void crewWhoHaveNotStartedYetHearAboutTheDelay() throws OperationsException {
        // at 10:00 the crew of T3 is still at home, at 10:40 it is on its way
        assertEquals(List.of("announce T3 120 min late"), propose(new AnnounceDelaysStrategy(), "10:00",
                new TechnicalFault(at("10:00"), "YR-TSA", Duration.ofMinutes(200))));
        assertEquals(List.of(), propose(new AnnounceDelaysStrategy(), "10:40",
                new TechnicalFault(at("10:41"), "YR-TSA", Duration.ofMinutes(200))));
    }

    /**
     * Adds an aircraft whose only flights are in the evening.
     */
    private void addEveningAircraft(String type) {
        Aircraft aircraft = new AircraftFactory().create(type, "YR-TSE");
        eveningFlights.add(flight("E1", OTP, "18:00", CLJ, "19:00", aircraft));
        eveningFlights.add(flight("E2", CLJ, "20:00", OTP, "21:00", aircraft));
    }

    private List<String> propose(RecoveryStrategy strategy, String now, Disruption... disruptions)
            throws OperationsException {
        List<Flight> flights = new ArrayList<>(List.of(T1, T2, T3, T4, U1, U2, L1, L2));
        flights.addAll(eveningFlights);
        Schedule schedule = Schedule.of(flights);
        List<Duty> duties = new ArrayList<>();
        if (!eveningFlights.isEmpty()) {
            addCrew(duties, "E", 4, eveningFlights.toArray(new Flight[0]));
        }
        addCrew(duties, "A", 2, T1, T2);
        addCrew(duties, "B", 2, T3, T4);
        addCrew(duties, "U", 2, U1, U2);
        addCrew(duties, "L", 4, L1, L2);
        Repository<String, CrewMember> crew = new Repository<>("crew member");
        for (Duty duty : duties) {
            crew.add(duty.crewMember());
        }
        crew.add(cabinCrew("R1"));
        crew.addAll(reservePilots);

        SimulationEngine simulation = new SimulationEngine(schedule,
                new MaintenanceTracker(MaintenanceProgram.STANDARD, List.of()),
                new CrewPlan(crew, Roster.of(schedule, duties)), new EventBus());
        OperationsPlan plan = simulation.originalPlan();
        Set<String> sick = disruptions[0] instanceof CrewSickness sickness ? Set.of(sickness.crewId()) : Set.of();
        Situation situation = new Situation(at(now), plan,
                simulation.run(new Scenario("test", List.of(disruptions)), plan), sick);

        List<String> proposals = new ArrayList<>();
        for (RecoveryPlan proposal : strategy.propose(situation)) {
            List<String> actions = new ArrayList<>();
            for (RecoveryAction action : proposal.actions()) {
                actions.add(action.toString());
            }
            proposals.add(String.join(", ", actions));
        }
        return proposals;
    }

    private static void addCrew(List<Duty> duties, String prefix, int cabinCrew, Flight... flights) {
        List<Flight> roundTrip = List.of(flights);
        String type = flights[0].aircraft().spec().typeCode();
        duties.add(new Duty(captain(prefix + "-C", type), roundTrip));
        duties.add(new Duty(firstOfficer(prefix + "-F", type), roundTrip));
        for (int i = 1; i <= cabinCrew; i++) {
            duties.add(new Duty(cabinCrew(prefix + "-K" + i), roundTrip));
        }
    }

    /** A time in Bucharest on the day of the test flights. */
    private static Instant at(String time) {
        return Instant.parse("2027-06-14T" + time + ":00Z").minus(Duration.ofHours(3));
    }
}
