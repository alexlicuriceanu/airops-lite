package airops.recovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.flight;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import airops.common.OperationsException;
import airops.crew.CrewPlan;
import airops.crew.Duty;
import airops.fleet.Aircraft;
import airops.fleet.AircraftFactory;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.Schedule;
import airops.simulation.OperationsPlan;

class RecoveryActionTest {

    private static final Aircraft OTHER = new AircraftFactory().create("ATR72", "YR-TSD");
    private static final Flight T1 = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight T2 = flight("T2", CLJ, "09:40", OTP, "10:40", ATR72);
    private static final Flight T3 = flight("T3", OTP, "12:00", CLJ, "13:00", ATR72);
    private static final Flight U1 = flight("U1", OTP, "11:00", CLJ, "12:00", OTHER);

    /** Ten o'clock in Bucharest. */
    private static final Instant TEN = Instant.parse("2027-06-14T07:00:00Z");

    private OperationsPlan plan;

    @BeforeEach
    void createPlan() throws OperationsException {
        plan = new OperationsPlan(Schedule.of(List.of(T1, T2, T3, U1)), CrewPlan.empty());
        plan.assignDuties(List.of(new Duty(cabinCrew("K1"), List.of(T1, T2, T3)),
                new Duty(cabinCrew("K2"), List.of(U1))));
        plan.setEarliestDeparture("T3", Optional.of(TEN.minusSeconds(60)));
    }

    static List<RecoveryAction> everyAction() {
        return List.of(
                new MoveFlights(List.of(T3), ATR72, OTHER, TEN),
                new SwapAircraft(ATR72, OTHER, List.of(T3), List.of(U1), TEN),
                new CancelFlight(T3, DelayCause.WEATHER),
                new DelayFlight(U1, TEN.plusSeconds(3 * 3600)),
                new AssignReserveCrew(cabinCrew("K1"), new Duty(cabinCrew("K3"), List.of(T3))),
                new AssignReserveCrew(cabinCrew("K2"), new Duty(cabinCrew("K3"), List.of(U1))));
    }

    @ParameterizedTest
    @MethodSource("everyAction")
    void everyActionCanBeUndone(RecoveryAction action) {
        List<String> before = describePlan();

        Runnable undo = action.applyTo(plan);
        assertNotEquals(before, describePlan());

        undo.run();
        assertEquals(before, describePlan());
    }

    @Test
    void aSwapExchangesTheRemainingFlights() {
        new SwapAircraft(ATR72, OTHER, List.of(T3), List.of(U1), TEN).applyTo(plan);

        assertEquals(ATR72, plan.flight("T1").aircraft());
        assertEquals(OTHER, plan.flight("T3").aircraft());
        assertEquals(ATR72, plan.flight("U1").aircraft());
        assertEquals(Optional.of(TEN), plan.earliestDeparture("U1"));
    }

    @Test
    void aFlightCannotBeCancelledTwice() {
        CancelFlight cancel = new CancelFlight(T3, DelayCause.WEATHER);
        cancel.applyTo(plan);

        assertEquals(Optional.of(DelayCause.WEATHER), plan.cancellationCause(T3));
        assertThrows(IllegalStateException.class, () -> cancel.applyTo(plan));
    }

    @Test
    void anAnnouncedDelayMovesOnlyTheCrewThatStartsWithTheFlight() {
        Instant noon = TEN.plusSeconds(2 * 3600);
        new DelayFlight(U1, noon).applyTo(plan);
        new DelayFlight(T3, noon.plusSeconds(3600)).applyTo(plan);

        assertEquals(TEN.plusSeconds(3600), plan.duties().get(1).reportTime());
        assertEquals(new Duty(cabinCrew("K1"), List.of(T1, T2, T3)), plan.duties().get(0));
    }

    @Test
    void anAnnouncedDelayLooksAtTheFirstFlightThatIsNotCancelled() {
        new CancelFlight(T1, DelayCause.AIRLINE).applyTo(plan);
        new CancelFlight(T2, DelayCause.AIRLINE).applyTo(plan);
        new DelayFlight(T3, TEN.plusSeconds(3 * 3600)).applyTo(plan);

        assertEquals(new Duty(cabinCrew("K1"), List.of(T3), TEN.plusSeconds(2 * 3600)), plan.duties().get(0));
    }

    @Test
    void anAnnouncedDelayIgnoresCrewWithoutFlights() {
        new CancelFlight(U1, DelayCause.AIRLINE).applyTo(plan);
        List<Duty> before = plan.assignedDuties();

        new DelayFlight(T2, TEN.plusSeconds(3600)).applyTo(plan);

        assertEquals(before, plan.assignedDuties());
    }

    @Test
    void aReserveTakesOverTheLastFlights() {
        Duty replacement = new Duty(cabinCrew("K3"), List.of(T3));
        new AssignReserveCrew(cabinCrew("K1"), replacement).applyTo(plan);

        assertEquals(List.of(new Duty(cabinCrew("K1"), List.of(T1, T2)), new Duty(cabinCrew("K2"), List.of(U1)),
                replacement), plan.duties());
    }

    @Test
    void actionsDescribeThemselves() {
        List<String> descriptions = new ArrayList<>();
        for (RecoveryAction action : everyAction()) {
            descriptions.add(action.toString());
        }

        assertEquals(List.of(
                "YR-TSD takes over T3 OTP-CLJ from YR-TSA",
                "swap YR-TSA (from T3) with YR-TSD (from U1)",
                "cancel T3 OTP-CLJ",
                "announce U1 120 min late",
                "Cabin crew Name K3 (K3) takes over from Cabin crew Name K1 (K1) at T3",
                "Cabin crew Name K3 (K3) takes over from Cabin crew Name K2 (K2) at U1"), descriptions);
        assertEquals("swap YR-TSA (from T3) with YR-TSD (no flights left)",
                new SwapAircraft(ATR72, OTHER, List.of(T3), List.of(), TEN).toString());
    }

    private List<String> describePlan() {
        List<String> description = new ArrayList<>();
        for (Flight flight : List.of(T1, T2, T3, U1)) {
            description.add(flight.number() + " " + plan.flight(flight.number()).aircraft()
                    + " " + plan.cancellationCause(flight) + " " + plan.earliestDeparture(flight.number()));
        }
        description.add(plan.assignedDuties().toString());
        return description;
    }
}
