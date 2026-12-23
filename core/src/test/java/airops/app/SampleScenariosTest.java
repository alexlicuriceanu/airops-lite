package airops.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.network.OperationsDay;
import airops.report.CompensationReport;
import airops.report.CrewReport;
import airops.report.OpsReport;
import airops.simulation.EventBus;
import airops.simulation.SimulationEngine;
import airops.simulation.SimulationResult;

/**
 * Plays the scenarios in {@code data/scenarios} on the full sample airline.
 */
class SampleScenariosTest {

    private static final Path DATA = Fixtures.sampleDataFolder();

    private Airline airline;
    private CrewPlan crewPlan;

    @BeforeEach
    void loadAirline() throws IOException, OperationsException {
        airline = new AirlineLoader().load("Fictional Airline", DATA);
        crewPlan = new CrewPlanLoader().load(airline, DATA);
    }

    @Test
    void aNormalDayHasNoDelays() throws IOException, OperationsException {
        SimulationResult result = simulate("normal_day.csv");

        assertEquals(Map.of(), delays(result.day()));
        assertEquals(List.copyOf(crewPlan.roster().duties()), result.duties());
        assertEquals(List.of(), new CrewReport(result.duties(), result.day()).overLimit());
    }

    @Test
    void anAircraftFaultDelaysTheRestOfItsRotation() throws IOException, OperationsException {
        OperationsDay day = simulate("aircraft_fault.csv").day();

        // PBK128 waits in London from 09:50 to 14:00 Bucharest time; each stop then makes up 10 minutes
        assertEquals(Map.of("PBK128", 250L, "PBK129", 240L, "PBK130", 230L, "PBK131", 220L, "PBK132", 210L),
                delays(day));

        // with 100 passengers each: one medium flight at 400 euros and four short ones at 250
        assertEquals(140_000, compensation(day).totalEuros());
        assertEquals(5, compensation(day).flights());
    }

    @Test
    void morningFogDelaysManyFlightsButOwesNothing() throws IOException, OperationsException {
        OperationsDay day = simulate("morning_fog.csv").day();
        Map<DelayCause, Long> minutesByCause = new OpsReport(day.outcomes()).delayMinutesByCause();

        assertTrue(minutesByCause.get(DelayCause.WEATHER) > 0);
        assertTrue(minutesByCause.get(DelayCause.LATE_INCOMING_AIRCRAFT) > 0);
        assertEquals(0, minutesByCause.get(DelayCause.AIRLINE));
        assertFalse(delays(day).containsKey("PBK101"), "the first flight leaves before the fog");
        assertEquals(135, delays(day).get("PBK127"), "Otopeni opens at 08:15 instead of 06:00");
        assertEquals(0, compensation(day).totalEuros());
    }

    @Test
    void sickCrewDelayTheirFlightsUntilTheReplacementArrives() throws IOException, OperationsException {
        SimulationResult result = simulate("crew_sickness.csv");
        Map<String, Long> delays = delays(result.day());

        assertEquals(30, delays.get("PBK127"), "a captain is called at 05:00 and ready at 06:30");
        assertFalse(delays.containsKey("PBK157"), "the reserve is ready at 07:00, in time for 07:15");
        assertEquals(210, delays.get("PBK134"), "the first officer first has to travel to Paris");
        assertEquals(190, delays.get("PBK165"), "without a reserve, someone on a day off is ready at 18:00");
        assertEquals(10, delays.get("PBK129"), "the reserve is on time; the aircraft is still late from PBK127");
        assertEquals(7, compensation(result.day()).flights());
        assertFalse(new CrewReport(result.duties(), result.day()).overLimit().isEmpty());
    }

    private SimulationResult simulate(String scenarioFile) throws IOException, OperationsException {
        MaintenanceTracker maintenance = new MaintenanceTracker(MaintenanceProgram.STANDARD,
                new UsageLoader(airline).load(DATA.resolve("maintenance.csv")));
        return new SimulationEngine(airline.schedule(), maintenance, crewPlan, new EventBus())
                .run(new ScenarioLoader(airline, crewPlan).load(DATA.resolve("scenarios").resolve(scenarioFile)));
    }

    private static CompensationReport compensation(OperationsDay day) {
        return new CompensationReport(
                new CompensationCalculator(List.of(new Eu261Policy()), flight -> 100).claimsFor(day));
    }

    private static Map<String, Long> delays(OperationsDay day) {
        Map<String, Long> minutesByFlight = new TreeMap<>();
        for (FlightOutcome outcome : day.outcomes()) {
            long minutes = ((OperatedFlight) outcome).arrivalDelay().toMinutes();
            if (minutes > 0) {
                minutesByFlight.put(outcome.flight().number(), minutes);
            }
        }
        return minutesByFlight;
    }
}
