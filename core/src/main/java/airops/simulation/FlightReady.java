package airops.simulation;

import java.time.Instant;

import airops.network.Flight;

/**
 * A flight has reached its departure time with its aircraft in place, and asks to leave.
 */
public record FlightReady(Instant time, Flight flight) implements OpsEvent {
}
