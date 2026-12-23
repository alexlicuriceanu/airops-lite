package airops.simulation;

import java.time.Duration;
import java.time.Instant;

import airops.fleet.Aircraft;

/**
 * An aircraft has no flight hours or cycles left and is grounded for its regular check.
 */
public record MaintenanceStarted(Instant time, Aircraft aircraft, Duration duration) implements OpsEvent {
}
