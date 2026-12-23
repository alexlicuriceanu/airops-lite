package airops.report;

import java.time.Duration;
import java.util.function.Predicate;

import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;

/**
 * Conditions for choosing flights, which can be combined with {@code and}, {@code or} and {@code negate}.
 * For example, {@code departsFrom("OTP").and(delayedAtLeast(Duration.ofMinutes(15)))}.
 */
public final class OutcomeFilters {

    private OutcomeFilters() {
        // static methods only
    }

    public static Predicate<FlightOutcome> departsFrom(String airportCode) {
        return outcome -> outcome.flight().origin().code().equals(airportCode);
    }

    public static Predicate<FlightOutcome> arrivesAt(String airportCode) {
        return outcome -> outcome.flight().destination().code().equals(airportCode);
    }

    /**
     * Chooses flights that were operated and arrived at least this late.
     */
    public static Predicate<FlightOutcome> delayedAtLeast(Duration delay) {
        return outcome -> outcome instanceof OperatedFlight operated && operated.arrivalDelay().compareTo(delay) >= 0;
    }

    public static Predicate<FlightOutcome> cancelled() {
        return CancelledFlight.class::isInstance;
    }

    /**
     * Chooses flights that were late or cancelled for this reason.
     */
    public static Predicate<FlightOutcome> causedBy(DelayCause cause) {
        return outcome -> outcome.cause().filter(cause::equals).isPresent();
    }
}
