package airops.recovery;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import airops.crew.CrewMember;
import airops.crew.Duty;
import airops.crew.ReserveFinder;
import airops.network.Flight;
import airops.report.CrewReport;
import airops.report.DutyTime;

/**
 * Relieves crew members who would work for longer than the rules allow. Someone in reserve takes over at the home
 * base, for the last flight or flights of the day.
 */
public final class ReserveCrewStrategy implements RecoveryStrategy {

    @Override
    public List<RecoveryPlan> propose(Situation situation) {
        Map<String, Duty> duties = situation.dutiesAsPlanned();
        List<CrewMember> reserves = situation.availableReserves();
        List<RecoveryPlan> plans = new ArrayList<>();

        CrewReport report = new CrewReport(situation.forecast().duties(), situation.forecast().day());
        for (DutyTime tooLong : report.overLimit()) {
            Duty duty = duties.get(tooLong.crewMember().id());
            if (duty != null) {
                addReplacements(duty, reserves, situation, plans);
            }
        }
        return plans;
    }

    private static void addReplacements(Duty duty, List<CrewMember> reserves, Situation situation,
                                        List<RecoveryPlan> plans) {
        List<Flight> flights = duty.flights();
        for (int i = 0; i < flights.size(); i++) {
            Flight handover = flights.get(i);
            if (handover.origin().equals(duty.crewMember().profile().homeBase())) {
                List<Flight> remaining = flights.subList(i, flights.size());
                situation.expectedDeparture(handover)
                        .map(departure -> departure.minus(Duty.REPORT_BEFORE_DEPARTURE))
                        .filter(reportTime -> !reportTime.isBefore(situation.earliestChange()))
                        .flatMap(reportTime ->
                                ReserveFinder.find(reserves, duty.crewMember(), remaining, reportTime))
                        .ifPresent(replacement -> plans.add(new RecoveryPlan(
                                List.of(new AssignReserveCrew(duty.crewMember(), replacement)))));
            }
        }
    }
}
