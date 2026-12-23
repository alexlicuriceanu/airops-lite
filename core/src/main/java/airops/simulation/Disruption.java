package airops.simulation;

/**
 * An event that comes from outside the plan and can make flights late.
 */
public sealed interface Disruption extends OpsEvent permits FlightDelay, TechnicalFault, AirportClosure,
        CrewSickness {
}
