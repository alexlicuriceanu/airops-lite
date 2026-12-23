package airops.simulation;

import java.time.Instant;

import airops.network.Flight;

/**
 * A flight has left the gate.
 */
public record FlightDeparted(Instant time, Flight flight) implements OpsEvent {
}
