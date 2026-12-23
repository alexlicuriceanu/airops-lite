package airops.recovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.function.ToIntFunction;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.compensation.CompensationCalculator;
import airops.compensation.Eu261Policy;
import airops.crew.CrewPlan;
import airops.fixtures.Fixtures;
import airops.fleet.MaintenanceProgram;
import airops.fleet.MaintenanceTracker;
import airops.io.AirlineLoader;
import airops.io.CrewPlanLoader;
import airops.io.ScenarioLoader;
import airops.io.UsageLoader;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.simulation.Disruption;
import airops.simulation.EventBus;
import airops.simulation.Scenario;
import airops.simulation.SimulationEngine;
import airops.simulation.SimulationResult;

/**
 * Recovers the full sample airline, with 100 passengers on every flight.
 */
class RecoveryEngineTest {

    private static final Path DATA = Fixtures.sampleDataFolder();
    private static final ToIntFunction<Flight> PASSENGERS = flight -> 100;

    private static ScenarioLoader scenarios;
    private static SimulationEngine simulation;
    private static CostModel costModel;
    private static RecoveryEngine engine;

    @BeforeAll
    static void loadSampleAirline() throws IOException, OperationsException {
        Airline airline = new AirlineLoader().load("Fictional Airline", DATA);
        CrewPlan crewPlan = new CrewPlanLoader().load(airline, DATA);
        MaintenanceTracker maintenance = new MaintenanceTracker(MaintenanceProgram.STANDARD,
                new UsageLoader(airline).load(DATA.resolve("maintenance.csv")));
        scenarios = new ScenarioLoader(airline, crewPlan);
        simulation = new SimulationEngine(airline.schedule(), maintenance, crewPlan, new EventBus());
        costModel = CostModel.standard(new CompensationCalculator(List.of(new Eu261Policy()), PASSENGERS),
                PASSENGERS, crewPlan.roster());
        engine = new RecoveryEngine(simulation, new SequentialScorer(simulation, costModel),
                RecoveryEngine.allStrategies(PASSENGERS));
    }

    @ParameterizedTest
    @ValueSource(strings = {"aircraft_fault", "bad_day", "morning_fog"})
    void recoveringIsCheaperThanAcceptingTheDelay(String name) throws IOException, OperationsException {
        Scenario scenario = load(name);

        Recovery recovery = engine.recover(scenario);

        assertFalse(recovery.decisions().isEmpty());
        assertTrue(costModel.costOf(recovery.result()).totalEuros()
                < costModel.costOf(simulation.run(scenario)).totalEuros());
    }

    @Test
    void theSavingsAddUpWhenEverythingIsKnownAtOnce() throws IOException, OperationsException {
        Scenario scenario = load("aircraft_fault");

        Recovery recovery = engine.recover(scenario);

        long saved = 0;
        for (Decision decision : recovery.decisions()) {
            saved += decision.savedEuros();
        }
        assertEquals(costModel.costOf(simulation.run(scenario)).totalEuros() - saved,
                costModel.costOf(recovery.result()).totalEuros());
    }

    @Test
    void anAircraftWithABreakSavesTheTripToRome() throws IOException, OperationsException {
        Recovery recovery = engine.recover(load("aircraft_fault"));

        assertEquals(1, recovery.decisions().size());
        assertEquals("YR-AAG takes over FA119 OTP-FCO, FA120 FCO-OTP from YR-AAD",
                recovery.decisions().get(0).plan().actions().get(0).toString());
        // only the flight from London is late: 270 minutes and 400 euros for each of 100 passengers,
        // and its crew of six works 30 minutes too long
        assertEquals(9_000 + 40_000 + 3_600, costModel.costOf(recovery.result()).totalEuros());
    }

    @Test
    void aFewLateFlightsAreAccepted() throws IOException, OperationsException {
        assertEquals(List.of(), engine.recover(load("crew_sickness")).decisions());
    }

    @Test
    void aNormalDayIsLeftAlone() throws IOException, OperationsException {
        Recovery recovery = engine.recover(load("normal_day"));

        assertEquals(List.of(), recovery.decisions());
        assertEquals(simulation.run(load("normal_day")).day().outcomes().size(),
                recovery.result().day().outcomes().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"aircraft_fault", "bad_day", "crew_sickness", "morning_fog"})
    void parallelScoringGivesTheSameDecisions(String name) throws IOException, OperationsException {
        try (ParallelScorer parallel = new ParallelScorer(simulation, costModel, 4)) {
            Recovery inParallel =
                    new RecoveryEngine(simulation, parallel, RecoveryEngine.allStrategies(PASSENGERS))
                            .recover(load(name));

            assertEquals(engine.recover(load(name)).decisions(), inParallel.decisions());
        }
    }

    @Test
    void laterDisruptionsDoNotChangeEarlierDecisions() throws IOException, OperationsException {
        Scenario scenario = load("bad_day");
        List<Decision> all = engine.recover(scenario).decisions();
        Instant lastDecision = all.get(all.size() - 1).time();

        List<Disruption> earlier = new ArrayList<>(scenario.disruptions());
        earlier.removeIf(disruption -> !disruption.time().isBefore(lastDecision));
        List<Decision> expected = new ArrayList<>(all);
        expected.removeIf(decision -> decision.time().equals(lastDecision));

        assertEquals(expected, engine.recover(new Scenario("bad day", earlier)).decisions());
    }

    @ParameterizedTest
    @ValueSource(strings = {"aircraft_fault", "bad_day", "morning_fog"})
    void decisionsDoNotChangeThePast(String name) throws IOException, OperationsException {
        Scenario scenario = load(name);
        SimulationResult before = simulation.run(scenario);
        Recovery recovery = engine.recover(scenario);
        Instant firstDecision = recovery.decisions().get(0).time();

        int departedBefore = 0;
        for (FlightOutcome outcome : before.day().outcomes()) {
            if (((OperatedFlight) outcome).actualDeparture().toInstant().isBefore(firstDecision)) {
                assertTrue(recovery.result().day().outcomes().contains(outcome), () -> "changed: " + outcome);
                departedBefore++;
            }
        }
        for (FlightOutcome outcome : recovery.result().day().outcomes()) {
            if (outcome instanceof OperatedFlight operated
                    && operated.actualDeparture().toInstant().isBefore(firstDecision)) {
                departedBefore--;
            }
        }
        assertEquals(0, departedBefore, "no flight may be moved into the past");
    }

    @Test
    void aPlanThatCannotBeAppliedIsReported() throws IOException, OperationsException {
        Flight flight = simulation.originalPlan().flight("FA101");
        CancelFlight cancel = new CancelFlight(flight, DelayCause.AIRLINE);
        List<RecoveryPlan> cancelledTwice = List.of(new RecoveryPlan(List.of(cancel, cancel)));
        Scenario scenario = load("normal_day");

        assertThrows(IllegalStateException.class, () -> new SequentialScorer(simulation, costModel)
                .score(simulation.originalPlan(), scenario, cancelledTwice));
        try (ParallelScorer parallel = new ParallelScorer(simulation, costModel, 2)) {
            assertThrows(CompletionException.class,
                    () -> parallel.score(simulation.originalPlan(), scenario, cancelledTwice));
        }
    }

    @Test
    void scoringLeavesThePlanAsItWas() throws IOException, OperationsException {
        SequentialScorer scorer = new SequentialScorer(simulation, costModel);
        Flight flight = simulation.originalPlan().flight("FA101");
        RecoveryPlan cancel = new RecoveryPlan(List.of(new CancelFlight(flight, DelayCause.AIRLINE)));

        List<Long> costs = scorer.score(simulation.originalPlan(), load("normal_day"),
                List.of(RecoveryPlan.ACCEPT_THE_DELAY, cancel, RecoveryPlan.ACCEPT_THE_DELAY));

        assertEquals(0, costs.get(0));
        // 100 passengers at 250 euros and 50 euros of care, and 70 seats at 75 euros
        assertEquals(25_000 + 5_000 + 5_250, costs.get(1));
        assertEquals(0, costs.get(2));
    }

    private static Scenario load(String name) throws IOException, OperationsException {
        return scenarios.load(DATA.resolve("scenarios").resolve(name + ".csv"));
    }
}
