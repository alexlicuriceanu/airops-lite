package airops.compensation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;

import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperationsDay;

/**
 * Applies the compensation policies to a day of operations.
 */
public final class CompensationCalculator {

    private final List<CompensationPolicy> policies;
    private final ToIntFunction<Flight> passengerCount;

    /**
     * @param passengerCount how many passengers a flight carries, such as {@code flight -> 150}
     */
    public CompensationCalculator(List<CompensationPolicy> policies, ToIntFunction<Flight> passengerCount) {
        this.policies = List.copyOf(policies);
        this.passengerCount = passengerCount;
    }

    /**
     * Lists what is owed, in order of scheduled departure. Policies are independent, so a flight can have several claims.
     */
    public List<Claim> claimsFor(OperationsDay day) {
        List<Claim> claims = new ArrayList<>();
        Map<String, DelayCause> rootCauseByTailNumber = new HashMap<>();

        for (FlightOutcome outcome : day.outcomes()) {
            String tailNumber = outcome.flight().aircraft().tailNumber();
            Optional<DelayCause> rootCause = outcome.cause()
                    .map(cause -> rootCause(cause, rootCauseByTailNumber.get(tailNumber)));

            rootCause.ifPresentOrElse(
                    cause -> rootCauseByTailNumber.put(tailNumber, cause),
                    () -> rootCauseByTailNumber.remove(tailNumber));
            rootCause.ifPresent(cause -> claims.addAll(claimsFor(outcome, cause)));
        }
        return claims;
    }

    /**
     * Follows a late incoming aircraft back to the reason why it was late. If its previous flight does not explain
     * the delay, the airline is responsible.
     */
    private static DelayCause rootCause(DelayCause cause, DelayCause rootCauseOfPreviousFlight) {
        if (cause != DelayCause.LATE_INCOMING_AIRCRAFT) {
            return cause;
        }
        return rootCauseOfPreviousFlight == null ? DelayCause.AIRLINE : rootCauseOfPreviousFlight;
    }

    private List<Claim> claimsFor(FlightOutcome outcome, DelayCause rootCause) {
        int passengers = passengerCount.applyAsInt(outcome.flight());
        DisruptedFlight disrupted = new DisruptedFlight(outcome, rootCause, passengers);

        List<Claim> claims = new ArrayList<>();
        for (CompensationPolicy policy : policies) {
            long amount = policy.amountOwedEuros(disrupted);
            if (amount > 0) {
                claims.add(new Claim(outcome.flight(), policy.name(), passengers, amount));
            }
        }
        return claims;
    }
}
