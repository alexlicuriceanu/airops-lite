package airops.network;

import java.util.Objects;
import java.util.Optional;

/**
 * A flight that did not take place.
 */
public record CancelledFlight(Flight flight, DelayCause reason) implements FlightOutcome {

    public CancelledFlight {
        Objects.requireNonNull(flight, "flight");
        Objects.requireNonNull(reason, "reason");
    }

    @Override
    public Optional<DelayCause> cause() {
        return Optional.of(reason);
    }
}
