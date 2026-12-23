package airops.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.crew.CrewPlan;
import airops.fleet.MaintenanceProgram;
import airops.fleet.MaintenanceTracker;
import airops.io.AirlineLoader;
import airops.io.CrewPlanLoader;
import airops.io.OutcomeLoader;
import airops.io.ScenarioLoader;
import airops.io.UsageLoader;
import airops.network.OperationsDay;
import airops.simulation.Scenario;

/**
 * Everything that the data folder says about the airline.
 *
 * @param recordedDay how a past day went
 */
record AirlineData(Airline airline, CrewPlan crewPlan, MaintenanceTracker maintenance, OperationsDay recordedDay,
                   List<Scenario> scenarios) {

    private static final String AIRLINE_NAME = "Fictional Airline";

    static AirlineData load(Path folder) throws IOException, OperationsException {
        Airline airline = new AirlineLoader().load(AIRLINE_NAME, folder);
        CrewPlan crewPlan = new CrewPlanLoader().load(airline, folder);
        return new AirlineData(airline, crewPlan,
                new MaintenanceTracker(MaintenanceProgram.STANDARD,
                        new UsageLoader(airline).load(folder.resolve("maintenance.csv"))),
                OperationsDay.of(airline.schedule(),
                        new OutcomeLoader(airline.schedule()).load(folder.resolve("outcomes.csv"))),
                new ScenarioLoader(airline, crewPlan).loadAll(folder.resolve("scenarios")));
    }

    /**
     * The scenario with this name, or all of them if there is no name.
     *
     * @param name such as "aircraft_fault", like the name of its file
     * @throws UsageException if there is no such scenario
     */
    List<Scenario> scenarios(Optional<String> name) throws UsageException {
        return name.isPresent() ? List.of(scenario(name.get())) : scenarios;
    }

    Scenario scenario(String name) throws UsageException {
        StringJoiner known = new StringJoiner(", ");
        for (Scenario scenario : scenarios) {
            String fileName = scenario.name().replace(' ', '_');
            if (fileName.equals(name)) {
                return scenario;
            }
            known.add(fileName);
        }
        throw new UsageException("Unknown scenario: " + name + ". Choose one of " + known);
    }
}
