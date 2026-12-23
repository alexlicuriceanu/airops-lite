package airops.recovery;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import airops.crew.Duty;
import airops.network.Flight;

/**
 * Tells crew members who have not started to work yet that their first flight is late.
 */
public final class AnnounceDelaysStrategy implements RecoveryStrategy {

    private static final Duration WORTH_ANNOUNCING = Duration.ofMinutes(15);

    @Override
    public List<RecoveryPlan> propose(Situation situation) {
        List<Duty> duties = new ArrayList<>(situation.dutiesAsPlanned().values());
        List<RecoveryPlan> plans = new ArrayList<>();
        for (Flight flight : situation.flights()) {
            if (situation.expectedDelay(flight).compareTo(WORTH_ANNOUNCING) >= 0) {
                situation.expectedDeparture(flight)
                        .filter(departure -> canStartLater(flight, departure, duties, situation))
                        .ifPresent(departure ->
                                plans.add(new RecoveryPlan(List.of(new DelayFlight(flight, departure)))));
            }
        }
        return plans;
    }

    private static boolean canStartLater(Flight flight, Instant departure, List<Duty> duties, Situation situation) {
        Instant newReportTime = departure.minus(Duty.REPORT_BEFORE_DEPARTURE);
        for (Duty duty : duties) {
            if (duty.firstFlight().equals(flight) && duty.reportTime().isBefore(newReportTime)) {
                // everyone who starts with this flight does so at the same time
                return !duty.reportTime().isBefore(situation.earliestChange());
            }
        }
        return false;
    }
}
