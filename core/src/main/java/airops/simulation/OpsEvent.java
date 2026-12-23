package airops.simulation;

import java.time.Instant;

/**
 * Something that happens at a certain time during a simulated day.
 */
public sealed interface OpsEvent
        permits Disruption, FlightReady, FlightHeld, FlightDeparted, FlightApproaching,
        FlightLanded, MaintenanceStarted, RepairStarted, ReserveCalled {

    Instant time();
}
