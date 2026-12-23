package airops.recovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.JFK;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.flight;
import static airops.fixtures.Fixtures.operated;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import airops.common.OperationsException;
import airops.compensation.CompensationCalculator;
import airops.compensation.Eu261Policy;
import airops.crew.Duty;
import airops.crew.Roster;
import airops.fixtures.SmallDay;
import airops.fleet.AircraftFactory;
import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperationsDay;
import airops.network.Schedule;
import airops.simulation.SimulationResult;

/**
 * Prices the small day with 100 passengers on every flight: delays of 20, 14 and 15 minutes, one early arrival,
 * and two cancelled flights of a turboprop with 70 seats.
 */
class CostModelTest {

    private static final CompensationCalculator EU261 =
            new CompensationCalculator(List.of(new Eu261Policy()), flight -> 100);

    private SimulationResult result;

    @BeforeEach
    void createResult() throws OperationsException {
        // on duty from 04:00 until 15:45, 45 minutes more than the limit of 11 hours
        Duty tooLong = new Duty(cabinCrew("K1"),
                List.of(SmallDay.TO_LONDON.flight(), SmallDay.FROM_LONDON.flight()),
                Instant.parse("2027-06-14T01:00:00Z"));
        result = new SimulationResult(dayOf(SmallDay.OUTCOMES), List.of(tooLong));
    }

    @Test
    void everyTermIsMeasuredInItsOwnUnit() {
        assertEquals(4_900, CostTerms.passengerDelayMinutes(flight -> 100).measure(result));
        assertEquals(50_000, CostTerms.compensationEuros(EU261).measure(result));
        assertEquals(200, CostTerms.cancelledPassengers(flight -> 100).measure(result));
        assertEquals(2 * 70 * 75, CostTerms.cancellationEuros(result));
        assertEquals(45, CostTerms.crewOvertimeMinutes(result));
        assertEquals(1, CostTerms.reservesCalled(Roster.empty()).measure(result));
    }

    @Test
    void theStandardModelAddsUpAllTerms() {
        Cost cost = CostModel.standard(EU261, flight -> 100, Roster.empty()).costOf(result);

        assertEquals(Map.of("Passenger delay", 1_633L, "Compensation", 50_000L, "Cancellations", 10_500L,
                "Passenger care", 10_000L, "Crew overtime", 900L, "Reserve crew", 300L), cost.eurosByTerm());
        assertEquals(73_333, cost.totalEuros());
        assertEquals("Passenger delay", cost.eurosByTerm().keySet().iterator().next());
        assertThrows(UnsupportedOperationException.class, () -> cost.eurosByTerm().clear());
    }

    @Test
    void theWeightsCanBeChosen() {
        CostModel model = new CostModel(List.of(
                new CostModel.WeightedTerm("Flights", 2.5, day -> 3),
                new CostModel.WeightedTerm("Cancellations", 0, CostTerms::cancellationEuros)));

        assertEquals(new Cost(Map.of("Flights", 8L, "Cancellations", 0L)), model.costOf(result));
    }

    @Test
    void largeAircraftCostMoreToCancel() throws OperationsException {
        Flight wide = flight("W1", OTP, "09:00", JFK, "11:30", new AircraftFactory().create("B787", "YR-TSW"));
        Flight narrow = flight("N1", OTP, "09:00", CLJ, "10:00", new AircraftFactory().create("A320", "YR-TSN"));
        Flight operated = flight("T1", OTP, "09:00", CLJ, "10:00", ATR72);

        assertEquals(280 * 165 + 180 * 75, CostTerms.cancellationEuros(new SimulationResult(dayOf(List.of(
                new CancelledFlight(wide, DelayCause.AIRLINE), new CancelledFlight(narrow, DelayCause.AIRLINE),
                operated(operated, "09:00", "10:00", null))), List.of())));
    }

    private static OperationsDay dayOf(List<FlightOutcome> outcomes) throws OperationsException {
        List<Flight> flights = new ArrayList<>();
        for (FlightOutcome outcome : outcomes) {
            flights.add(outcome.flight());
        }
        return OperationsDay.of(Schedule.of(flights), outcomes);
    }
}
