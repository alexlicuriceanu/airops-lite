package airops.simulation;

import java.util.List;
import java.util.Objects;

/**
 * The disruptions that hit the airline on a simulated day.
 */
public record Scenario(String name, List<Disruption> disruptions) {

    public Scenario {
        Objects.requireNonNull(name, "name");
        disruptions = List.copyOf(disruptions);
    }
}
