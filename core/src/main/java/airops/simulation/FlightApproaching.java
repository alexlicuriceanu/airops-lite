package airops.simulation;

import java.time.Instant;

import airops.network.Flight;

/**
 * A flight has reached its destination and asks to land.
 */
public record FlightApproaching(Instant time, Flight flight) implements OpsEvent {
}
