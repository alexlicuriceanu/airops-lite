package airops.simulation;

import java.time.Instant;
import java.util.Optional;

import airops.crew.CrewMember;
import airops.network.Flight;

/**
 * The airline looks for someone to take over from a sick crew member.
 *
 * @param replacement   who takes over, or empty if no one in reserve may do so and someone on a day off is called in
 * @param firstFlight   the first flight that needs the replacement
 * @param readyAt       when the replacement is ready to leave
 */
public record ReserveCalled(Instant time, CrewMember sick, Optional<CrewMember> replacement, Flight firstFlight,
                            Instant readyAt) implements OpsEvent {
}
