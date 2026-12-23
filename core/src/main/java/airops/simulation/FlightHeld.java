package airops.simulation;

import java.time.Instant;

import airops.network.DelayCause;
import airops.network.Flight;

/**
 * A flight that asked to leave has to wait at the gate.
 */
public record FlightHeld(Instant time, Flight flight, Instant until, DelayCause cause) implements OpsEvent {
}
