package airops.simulation;

import java.time.Instant;

/**
 * A crew member falls ill and cannot work on the flights that have not left yet.
 */
public record CrewSickness(Instant time, String crewId) implements Disruption {
}
