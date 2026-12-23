package airops.compensation;

import airops.network.DelayCause;
import airops.network.FlightOutcome;

/**
 * A flight that was late or cancelled, with what a policy needs to know about it.
 *
 * @param rootCause  why it really happened; never {@link DelayCause#LATE_INCOMING_AIRCRAFT}, but the reason
 *                   why the incoming aircraft was late
 * @param passengers the number of passengers on the flight
 */
public record DisruptedFlight(FlightOutcome outcome, DelayCause rootCause, int passengers) {
}
