package airops.compensation;

import java.time.Duration;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.OperatedFlight;

/**
 * Compensation under EU Regulation 261/2004, for an airline based in the EU.
 * <p>
 * Passengers are compensated when they arrive three hours late or more, or when the flight is cancelled at short
 * notice, unless extraordinary circumstances caused it. Technical faults are part of running an airline and do not
 * count as extraordinary. When several causes add up, only the main one is looked at, which is simpler than the law.
 */
public final class Eu261Policy implements CompensationPolicy {

    private static final Duration LONG_DELAY = Duration.ofHours(3);

    private static final Set<DelayCause> EXTRAORDINARY = Collections.unmodifiableSet(
            EnumSet.of(DelayCause.WEATHER, DelayCause.AIR_TRAFFIC_CONTROL, DelayCause.SECURITY));

    @Override
    public String name() {
        return "EU261";
    }

    @Override
    public long amountOwedEuros(DisruptedFlight disrupted) {
        if (!isCovered(disrupted.outcome().flight()) || EXTRAORDINARY.contains(disrupted.rootCause())) {
            return 0;
        }
        return (long) amountPerPassenger(disrupted) * disrupted.passengers();
    }

    private static boolean isCovered(Flight flight) {
        return flight.origin().isInEu() || flight.destination().isInEu();
    }

    private static int amountPerPassenger(DisruptedFlight disrupted) {
        return switch (disrupted.outcome()) {
            case CancelledFlight cancelled -> cancelled.flight().eu261AmountEuros();
            case OperatedFlight operated -> operated.arrivalDelay().compareTo(LONG_DELAY) >= 0
                    ? operated.flight().eu261AmountEuros(operated.arrivalDelay())
                    : 0;
        };
    }
}
