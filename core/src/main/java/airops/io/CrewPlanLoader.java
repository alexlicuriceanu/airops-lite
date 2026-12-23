package airops.io;

import java.io.IOException;
import java.nio.file.Path;

import airops.airline.Airline;
import airops.common.OperationsException;
import airops.common.Repository;
import airops.crew.CrewMember;
import airops.crew.CrewPlan;
import airops.crew.Roster;

/**
 * Loads the crew and their duties from a folder with {@code crew.csv} and {@code roster.csv}.
 */
public final class CrewPlanLoader {

    /**
     * @throws IOException         if a file cannot be read
     * @throws OperationsException if a file has invalid data, a duty breaks a rule or a flight has too few crew members
     */
    public CrewPlan load(Airline airline, Path folder) throws IOException, OperationsException {
        Repository<String, CrewMember> crew = new Repository<>("crew member");
        crew.addAll(new CrewLoader(airline).load(folder.resolve("crew.csv")));

        Roster roster = Roster.of(airline.schedule(),
                new DutyLoader(airline.schedule(), crew).load(folder.resolve("roster.csv")));
        return new CrewPlan(crew, roster);
    }
}
