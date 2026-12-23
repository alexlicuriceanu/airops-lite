package airops.recovery;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import airops.crew.Duty;
import airops.network.Flight;
import airops.simulation.OperationsPlan;

/**
 * Announces early that a flight will leave late. The flight gains nothing, but the crew members who start their day
 * with it can stay at home for longer, so that they are not on duty while they wait.
 */
public record DelayFlight(Flight flight, Instant newDeparture) implements RecoveryAction {

    @Override
    public Runnable applyTo(OperationsPlan plan) {
        Optional<Instant> previousDeparture = plan.earliestDeparture(flight.number());
        List<Duty> previousDuties = plan.assignedDuties();

        plan.setEarliestDeparture(flight.number(), Optional.of(newDeparture));
        plan.assignDuties(startLater(plan));
        return () -> {
            plan.setEarliestDeparture(flight.number(), previousDeparture);
            plan.assignDuties(previousDuties);
        };
    }

    private List<Duty> startLater(OperationsPlan plan) {
        Instant newReportTime = newDeparture.minus(Duty.REPORT_BEFORE_DEPARTURE);
        List<Duty> changed = new ArrayList<>();
        for (Duty duty : plan.assignedDuties()) {
            boolean startsLater = startsWithThisFlight(duty, plan) && duty.reportTime().isBefore(newReportTime);
            changed.add(startsLater ? new Duty(duty.crewMember(), duty.flights(), newReportTime) : duty);
        }
        return changed;
    }

    private boolean startsWithThisFlight(Duty duty, OperationsPlan plan) {
        for (Flight candidate : duty.flights()) {
            if (!plan.isCancelled(candidate)) {
                return candidate.equals(flight);
            }
        }
        return false;
    }

    @Override
    public String toString() {
        Duration delay = Duration.between(flight.scheduledDeparture().toInstant(), newDeparture);
        return "announce %s %d min late".formatted(flight.number(), delay.toMinutes());
    }
}
