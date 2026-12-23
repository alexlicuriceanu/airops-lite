package airops.recovery;

import java.util.ArrayList;
import java.util.List;

import airops.crew.CrewMember;
import airops.crew.Duty;
import airops.network.Flight;
import airops.simulation.OperationsPlan;

/**
 * Someone in reserve takes over the last flights of a crew member.
 *
 * @param replacement the duty of the reserve, with the flights to take over
 */
public record AssignReserveCrew(CrewMember relieved, Duty replacement) implements RecoveryAction {

    @Override
    public Runnable applyTo(OperationsPlan plan) {
        List<Duty> previousDuties = plan.assignedDuties();
        List<Duty> changed = new ArrayList<>();
        for (Duty duty : previousDuties) {
            if (duty.crewMember().equals(relieved)) {
                addWithoutReplacedFlights(changed, duty);
            } else {
                changed.add(duty);
            }
        }
        changed.add(replacement);
        plan.assignDuties(changed);
        return () -> plan.assignDuties(previousDuties);
    }

    private void addWithoutReplacedFlights(List<Duty> duties, Duty duty) {
        List<Flight> kept = new ArrayList<>(duty.flights());
        kept.removeAll(replacement.flights());
        if (!kept.isEmpty()) {
            duties.add(new Duty(relieved, kept, duty.reportTime()));
        }
    }

    @Override
    public String toString() {
        return "%s takes over from %s at %s".formatted(replacement.crewMember(), relieved,
                replacement.firstFlight().number());
    }
}
