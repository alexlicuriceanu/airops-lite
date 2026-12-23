package airops.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.flight;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import airops.common.OperationsException;
import airops.crew.CrewPlan;
import airops.crew.Duty;
import airops.fleet.Aircraft;
import airops.fleet.AircraftFactory;
import airops.fleet.MaintenanceProgram;
import airops.fleet.MaintenanceTracker;
import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.network.Schedule;

/**
 * Changes the plan of two turboprops that fly to Cluj and back, and plays the changed plan.
 */
class OperationsPlanTest {

    private static final Aircraft SECOND_ATR72 = new AircraftFactory().create("ATR72", "YR-TSD");

    private static final Flight T1 = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight T2 = flight("T2", CLJ, "09:40", OTP, "10:40", ATR72);
    private static final Flight T3 = flight("T3", OTP, "12:00", CLJ, "13:00", ATR72);
    private static final Flight T4 = flight("T4", CLJ, "13:40", OTP, "14:40", ATR72);
    private static final Flight U1 = flight("U1", OTP, "11:00", CLJ, "12:00", SECOND_ATR72);

    private SimulationEngine simulation;
    private OperationsPlan plan;

    @BeforeEach
    void createPlan() throws OperationsException {
        simulation = new SimulationEngine(Schedule.of(List.of(T1, T2, T3, T4, U1)),
                new MaintenanceTracker(MaintenanceProgram.STANDARD, List.of()), CrewPlan.empty(), new EventBus());
        plan = simulation.originalPlan();
    }

    @Test
    void startsAsTheSchedule() {
        assertEquals(List.of(T1, T2, U1, T3, T4), plan.flights());
        assertEquals(Map.of(ATR72, List.of(T1, T2, T3, T4), SECOND_ATR72, List.of(U1)), plan.flightsByAircraft());
        assertThrows(IllegalArgumentException.class, () -> plan.flight("X9"));
    }

    @Test
    void aCopyChangesOnItsOwn() {
        OperationsPlan copy = plan.copy();
        copy.assign("T3", SECOND_ATR72);
        copy.cancel("T1", DelayCause.WEATHER);
        copy.setEarliestDeparture("T2", Optional.of(at("10:00")));
        copy.assignDuties(List.of(new Duty(cabinCrew("K1"), List.of(T1))));

        assertEquals(ATR72, plan.flight("T3").aircraft());
        assertFalse(plan.isCancelled(T1));
        assertEquals(Optional.empty(), plan.earliestDeparture("T2"));
        assertEquals(List.of(), plan.duties());
        assertEquals(SECOND_ATR72, copy.copy().flight("T3").aircraft());
    }

    @Test
    void cancelledFlightsLeaveTheDutiesOfTheCrew() {
        Duty duty = new Duty(cabinCrew("K1"), List.of(T1, T2, T3));
        plan.assignDuties(List.of(duty, new Duty(cabinCrew("K2"), List.of(T3))));

        plan.cancel("T3", DelayCause.AIRLINE);

        assertEquals(List.of(new Duty(cabinCrew("K1"), List.of(T1, T2))), plan.duties());
        assertEquals(2, plan.assignedDuties().size());
    }

    @Test
    void cancelledFlightsGiveTheNextOnesTimeToCatchUp() throws OperationsException {
        plan.cancel("T1", DelayCause.AIRLINE);
        plan.cancel("T2", DelayCause.AIRLINE);

        // the repair ends at 11:30
        List<String> outcomes = play(new TechnicalFault(at("07:30"), "YR-TSA", Duration.ofHours(4)));

        assertEquals(List.of("T1 cancelled", "T2 cancelled", "U1 0", "T3 0", "T4 0"), outcomes);
    }

    @Test
    void anotherAircraftCanTakeOverAFlight() throws OperationsException {
        plan.assign("U1", ATR72);
        plan.assign("T3", SECOND_ATR72);
        plan.assign("T4", SECOND_ATR72);

        // the first aircraft is repaired until 13:00
        assertEquals(List.of("T1 0", "T2 0", "U1 120 AIRLINE", "T3 0", "T4 0"),
                play(new TechnicalFault(at("11:00"), "YR-TSA", Duration.ofHours(2))));
    }

    @Test
    void theCrewHasToArriveBeforeItCanChangeAircraft() throws OperationsException {
        plan.assign("T3", SECOND_ATR72);
        plan.assign("U1", ATR72);
        plan.assignDuties(List.of(new Duty(cabinCrew("K1"), List.of(T2, T3))));

        // T2 lands at 12:10, and the crew needs 30 minutes to reach the other aircraft
        List<String> outcomes = play(new FlightDelay(at("09:00"), "T2", Duration.ofMinutes(90), DelayCause.WEATHER));

        assertEquals("T3 40 AIRLINE", outcomes.get(3));
    }

    @Test
    void aFlightWaitsForItsEarliestDeparture() throws OperationsException {
        plan.setEarliestDeparture("T1", Optional.of(at("08:30")));

        assertEquals("T1 30 AIRLINE", play().get(0));
    }

    @Test
    void thePlanIsNotBlamedForDelaysWithAnotherCause() throws OperationsException {
        plan.setEarliestDeparture("T1", Optional.of(at("08:30")));

        assertEquals("T1 30 WEATHER",
                play(new FlightDelay(at("07:00"), "T1", Duration.ofMinutes(30), DelayCause.WEATHER)).get(0));
    }

    private List<String> play(Disruption... disruptions) throws OperationsException {
        List<String> outcomes = new ArrayList<>();
        Scenario scenario = new Scenario("test", List.of(disruptions));
        for (FlightOutcome outcome : simulation.run(scenario, plan).day().outcomes()) {
            String result = switch (outcome) {
                case CancelledFlight cancelled -> "cancelled";
                case OperatedFlight operated -> operated.arrivalDelay().toMinutes()
                        + operated.cause().map(cause -> " " + cause).orElse("");
            };
            outcomes.add(outcome.flight().number() + " " + result);
        }
        return outcomes;
    }

    /** A time in Bucharest on the day of the test flights. */
    private static Instant at(String time) {
        return Instant.parse("2027-06-14T" + time + ":00Z").minus(Duration.ofHours(3));
    }
}
