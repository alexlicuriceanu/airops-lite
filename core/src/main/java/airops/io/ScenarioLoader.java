package airops.io;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import airops.airline.Airline;
import airops.common.DataFormatException;
import airops.crew.CrewPlan;
import airops.simulation.Scenario;

/**
 * Loads scenarios. Each file is one scenario, named after the file: {@code aircraft_fault.csv} is "aircraft fault".
 */
public final class ScenarioLoader {

    private static final String EXTENSION = ".csv";

    private final DisruptionLoader disruptionLoader;

    public ScenarioLoader(Airline airline, CrewPlan crewPlan) {
        this.disruptionLoader = new DisruptionLoader(airline, crewPlan);
    }

    public Scenario load(Path file) throws IOException, DataFormatException {
        String fileName = file.getFileName().toString();
        String name = fileName.replace(EXTENSION, "").replace('_', ' ');
        return new Scenario(name, disruptionLoader.load(file));
    }

    /**
     * Loads every scenario of a folder, in order of file name.
     */
    public List<Scenario> loadAll(Path folder) throws IOException, DataFormatException {
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, "*" + EXTENSION)) {
            stream.forEach(files::add);
        }
        Collections.sort(files);

        List<Scenario> scenarios = new ArrayList<>();
        for (Path file : files) {
            scenarios.add(load(file));
        }
        return scenarios;
    }
}
