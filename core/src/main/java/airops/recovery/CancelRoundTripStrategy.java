package airops.recovery;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import airops.network.DelayCause;
import airops.network.Flight;

/**
 * Cancels a flight and the one back, so that the aircraft makes up time and is still where its next flight leaves.
 */
public final class CancelRoundTripStrategy implements RecoveryStrategy {

    private static final Duration WORTH_A_CANCELLATION = Duration.ofMinutes(60);

    @Override
    public List<RecoveryPlan> propose(Situation situation) {
        List<RecoveryPlan> plans = new ArrayList<>();
        for (List<Flight> flights : situation.flightsByAircraft().values()) {
            for (int i = 0; i + 1 < flights.size(); i++) {
                Flight out = flights.get(i);
                Flight back = flights.get(i + 1);
                boolean startsAtBase = out.origin().equals(flights.get(0).origin());
                if (startsAtBase && back.destination().equals(out.origin()) && situation.canChange(out)
                        && isLateFrom(i, flights, situation)) {
                    DelayCause cause = situation.expectedCause(out).orElse(DelayCause.AIRLINE);
                    plans.add(new RecoveryPlan(List.of(new CancelFlight(out, cause), new CancelFlight(back, cause))));
                }
            }
        }
        return plans;
    }

    private static boolean isLateFrom(int first, List<Flight> flights, Situation situation) {
        for (Flight flight : flights.subList(first, flights.size())) {
            if (situation.expectedDelay(flight).compareTo(WORTH_A_CANCELLATION) >= 0) {
                return true;
            }
        }
        return false;
    }
}
