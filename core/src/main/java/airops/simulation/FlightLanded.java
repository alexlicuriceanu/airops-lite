package airops.simulation;

import java.time.Instant;

import airops.network.Flight;

/**
 * A flight has landed and reached the gate.
 */
public record FlightLanded(Instant time, Flight flight) implements OpsEvent {
}
