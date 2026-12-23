package airops.simulation;

import java.time.Duration;
import java.time.Instant;

import airops.fleet.Aircraft;

/**
 * The repair of a technical fault begins: at once if the aircraft was on the ground, otherwise after it landed.
 */
public record RepairStarted(Instant time, Aircraft aircraft, Duration duration) implements OpsEvent {
}
