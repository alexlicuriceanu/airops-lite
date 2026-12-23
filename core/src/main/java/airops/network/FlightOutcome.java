package airops.network;

import java.util.Optional;

import airops.common.Identifiable;

/**
 * What happened to a scheduled flight: it was either operated or cancelled.
 */
public sealed interface FlightOutcome extends Identifiable<String> permits OperatedFlight, CancelledFlight {

    Flight flight();

    /**
     * The main reason for the delay or cancellation, or empty if the flight arrived on schedule.
     */
    Optional<DelayCause> cause();

    @Override
    default String id() {
        return flight().number();
    }
}
