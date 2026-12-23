package airops.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.LHR;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.flight;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import airops.common.OperationsException;
import airops.crew.CrewPlan;
import airops.fleet.AircraftUsage;
import airops.fleet.MaintenanceProgram;
import airops.fleet.MaintenanceTracker;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.network.Schedule;

/**
 * Plays small scenarios whose results were worked out by hand. The turboprop needs 30 minutes on the ground:
 * it has 10 minutes to spare before T2 and 50 before T3. The A320 flies to London and back.
 */
class SimulationEngineTest {

    private static final List<Flight> FLIGHTS = List.of(
            flight("T1", OTP, "08:00", CLJ, "09:00", ATR72),
            flight("T2", CLJ, "09:40", OTP, "10:40", ATR72),
            flight("T3", OTP, "12:00", CLJ, "13:00", ATR72),
            flight("L1", OTP, "08:00", LHR, "09:30", A320),
            flight("L2", LHR, "10:30", OTP, "15:30", A320));

    private final EventBus bus = new EventBus();
    private MaintenanceTracker maintenance = new MaintenanceTracker(MaintenanceProgram.STANDARD, List.of());
    private Schedule schedule;

    @BeforeEach
    void createSchedule() throws OperationsException {
        schedule = Schedule.of(FLIGHTS);
    }

    @Test
    void withoutDisruptionsEveryFlightIsOnSchedule() throws OperationsException {
        assertDelays(List.of("L1 0", "T1 0", "T2 0", "L2 0", "T3 0"));
    }

    @Test
    void aDelayShrinksWithTheSpareTimeBetweenFlights() throws OperationsException {
        assertDelays(List.of("L1 0", "T1 30 WEATHER", "T2 20 LATE_INCOMING_AIRCRAFT", "L2 0", "T3 0"),
                new FlightDelay(at("07:00"), "T1", minutes(30), DelayCause.WEATHER));
    }

    @Test
    void aDelayAnnouncedAfterTheDepartureHasNoEffect() throws OperationsException {
        assertDelays(List.of("L1 0", "T1 0", "T2 0", "L2 0", "T3 0"),
                new FlightDelay(at("08:05"), "T1", minutes(30), DelayCause.AIRLINE));
    }

    @Test
    void aFaultOnTheGroundIsRepairedAtOnce() throws OperationsException {
        // the repair ends at 08:30
        assertDelays(List.of("L1 0", "T1 30 AIRLINE", "T2 20 LATE_INCOMING_AIRCRAFT", "L2 0", "T3 0"),
                new TechnicalFault(at("07:30"), "YR-TSA", minutes(60)));
    }

    @Test
    void aFaultInTheAirIsRepairedAfterLanding() throws OperationsException {
        // the repair lasts from 09:00 to 10:00
        assertDelays(List.of("L1 0", "T1 0", "T2 20 AIRLINE", "L2 0", "T3 0"),
                new TechnicalFault(at("08:30"), "YR-TSA", minutes(60)));
    }

    @Test
    void aClosedAirportHoldsEveryDeparture() throws OperationsException {
        // Otopeni opens at 08:45; the A320 has 20 minutes to spare in London
        assertDelays(List.of("L1 45 WEATHER", "T1 45 WEATHER", "T2 35 LATE_INCOMING_AIRCRAFT",
                        "L2 25 LATE_INCOMING_AIRCRAFT", "T3 0"),
                new AirportClosure(at("07:30"), "OTP", minutes(75), DelayCause.WEATHER));
    }

    @Test
    void aFlightWaitsAtTheGateWhenItsDestinationIsClosed() throws OperationsException {
        // Cluj opens at 09:30, so T1 leaves at 08:30
        List<FlightOutcome> outcomes = run(new AirportClosure(at("07:00"), "CLJ", minutes(150), DelayCause.WEATHER));

        OperatedFlight toCluj = (OperatedFlight) outcomes.get(1);
        assertEquals(at("08:30"), toCluj.actualDeparture().toInstant());
        assertEquals(at("09:30"), toCluj.actualArrival().toInstant());
    }

    @Test
    void aFlightInTheAirWaitsUntilItsDestinationOpens() throws OperationsException {
        List<FlightOutcome> outcomes = run(new AirportClosure(at("08:30"), "CLJ", minutes(60), DelayCause.WEATHER));

        OperatedFlight toCluj = (OperatedFlight) outcomes.get(1);
        assertEquals(at("08:00"), toCluj.actualDeparture().toInstant());
        assertEquals(at("09:30"), toCluj.actualArrival().toInstant());
    }

    @Test
    void theLongerOfTwoClosuresCounts() throws OperationsException {
        assertDelays(List.of("L1 0", "T1 0", "T2 20 SECURITY", "L2 0", "T3 0"),
                new AirportClosure(at("09:05"), "CLJ", minutes(55), DelayCause.SECURITY),
                new AirportClosure(at("09:10"), "CLJ", minutes(35), DelayCause.WEATHER));
    }

    @Test
    void theCauseThatCostTheMostTimeIsReported() throws OperationsException {
        // closed until 08:20, then 10 minutes more for the baggage
        assertDelays(List.of("L1 20 WEATHER", "T1 30 WEATHER", "T2 20 LATE_INCOMING_AIRCRAFT", "L2 0", "T3 0"),
                new AirportClosure(at("07:30"), "OTP", minutes(50), DelayCause.WEATHER),
                new FlightDelay(at("07:00"), "T1", minutes(10), DelayCause.AIRLINE));
    }

    @Test
    void anAircraftWithoutHoursLeftIsCheckedBeforeItFlies() throws OperationsException {
        AircraftUsage almostDue = new AircraftUsage(ATR72, Duration.ofMinutes(599 * 60 + 30), 100);
        maintenance = new MaintenanceTracker(MaintenanceProgram.STANDARD, List.of(almostDue));
        List<MaintenanceStarted> checks = new ArrayList<>();
        bus.subscribe(MaintenanceStarted.class, checks::add);

        // the check takes 10 hours, so T1 leaves at 18:00
        assertDelays(List.of("L1 0", "T1 600 AIRLINE", "T2 590 LATE_INCOMING_AIRCRAFT", "L2 0",
                "T3 540 LATE_INCOMING_AIRCRAFT"));

        assertEquals(List.of(new MaintenanceStarted(at("08:00"), ATR72, Duration.ofHours(10))), checks);
        assertEquals(almostDue, maintenance.usageOf(ATR72), "the simulation must not change the starting values");
    }

    @Test
    void listenersHearWhenARepairReallyStarts() throws OperationsException {
        List<RepairStarted> repairs = new ArrayList<>();
        bus.subscribe(RepairStarted.class, repairs::add);

        run(new TechnicalFault(at("07:30"), "YR-TSB", minutes(20)),
                new TechnicalFault(at("08:10"), "YR-TSA", minutes(20)),
                new TechnicalFault(at("08:30"), "YR-TSA", minutes(40)));

        // the first aircraft is at the gate, the second one lands in Cluj at 09:00
        assertEquals(List.of(new RepairStarted(at("07:30"), A320, minutes(20)),
                new RepairStarted(at("09:00"), ATR72, minutes(60))), repairs);
    }

    @Test
    void disruptionsOfUnknownFlightsAndAircraftAreIgnored() throws OperationsException {
        assertDelays(List.of("L1 0", "T1 0", "T2 0", "L2 0", "T3 0"),
                new FlightDelay(at("07:00"), "X9", minutes(30), DelayCause.AIRLINE),
                new TechnicalFault(at("07:00"), "YR-XXX", minutes(30)));
    }

    @Test
    void listenersHearTheEventsInOrderOfTime() throws OperationsException {
        List<String> departures = new ArrayList<>();
        List<Instant> times = new ArrayList<>();
        bus.subscribe(FlightDeparted.class, departed -> departures.add(departed.flight().number()));
        bus.subscribe(OpsEvent.class, event -> times.add(event.time()));

        run(new FlightDelay(at("07:00"), "T1", minutes(5), DelayCause.AIRLINE));

        // L2 leaves London at 10:30, which is 12:30 in Bucharest
        assertEquals(List.of("L1", "T1", "T2", "T3", "L2"), departures);
        List<Instant> sorted = new ArrayList<>(times);
        sorted.sort(null);
        assertEquals(sorted, times);
    }

    @Test
    void theSameScenarioAlwaysGivesTheSameResult() throws OperationsException {
        Disruption fog = new AirportClosure(at("07:30"), "OTP", minutes(75), DelayCause.WEATHER);

        assertEquals(run(fog), run(fog));
    }

    private void assertDelays(List<String> expected, Disruption... disruptions) throws OperationsException {
        List<String> actual = new ArrayList<>();
        for (FlightOutcome outcome : run(disruptions)) {
            OperatedFlight operated = (OperatedFlight) outcome;
            String cause = operated.cause().map(value -> " " + value).orElse("");
            actual.add(outcome.flight().number() + " " + operated.arrivalDelay().toMinutes() + cause);
        }
        List<String> sortedExpected = new ArrayList<>(expected);
        sortedExpected.sort(null);
        actual.sort(null);
        assertEquals(sortedExpected, actual);
    }

    private List<FlightOutcome> run(Disruption... disruptions) throws OperationsException {
        Scenario scenario = new Scenario("test", List.of(disruptions));
        return List.copyOf(new SimulationEngine(schedule, maintenance, CrewPlan.empty(), bus)
                .run(scenario).day().outcomes());
    }

    /** A time in Bucharest on the day of the test flights. */
    private static Instant at(String time) {
        return Instant.parse("2027-06-14T" + time + ":00Z").minus(Duration.ofHours(3));
    }

    private static Duration minutes(long minutes) {
        return Duration.ofMinutes(minutes);
    }
}
