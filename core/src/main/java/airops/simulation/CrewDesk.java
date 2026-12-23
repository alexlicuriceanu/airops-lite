package airops.simulation;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import airops.common.LegalityException;
import airops.crew.CrewMember;
import airops.crew.CrewPlan;
import airops.crew.Duty;
import airops.crew.LegalityRule;
import airops.crew.LegalityRules;
import airops.network.Flight;

/**
 * Finds replacements for sick crew members during one run of the simulation, and keeps track of who works on what.
 */
final class CrewDesk {

    /** From the call until someone in reserve starts to work at the home base. */
    private static final Duration CALL_OUT = Duration.ofMinutes(30);
    private static final Duration CALL_OUT_ON_DAY_OFF = Duration.ofHours(7);

    private final LegalityRule rules = LegalityRules.forReserve();
    private final Map<String, Duty> dutyByCrewId = new LinkedHashMap<>();
    private final List<CrewMember> reserves;
    private final Map<String, Instant> crewReadyByFlight = new HashMap<>();

    CrewDesk(CrewPlan plan) {
        for (Duty duty : plan.roster().duties()) {
            dutyByCrewId.put(duty.crewMember().id(), duty);
        }
        this.reserves = new ArrayList<>(plan.reserves());
    }

    /**
     * Hands the flights that a sick crew member cannot work on to someone in reserve.
     *
     * @return what was arranged, or empty if the crew member has no flights left
     */
    Optional<ReserveCalled> replace(CrewSickness sickness, Predicate<Flight> hasDeparted) {
        reserves.removeIf(reserve -> reserve.id().equals(sickness.crewId()));
        Duty duty = dutyByCrewId.get(sickness.crewId());
        if (duty == null) {
            return Optional.empty();
        }
        List<Flight> remaining = new ArrayList<>(duty.flights());
        remaining.removeIf(hasDeparted);
        if (remaining.isEmpty()) {
            return Optional.empty();
        }
        endEarly(duty, remaining);

        Optional<Duty> replacement = findReserve(duty.crewMember(), remaining, sickness.time());
        replacement.ifPresent(found -> {
            reserves.remove(found.crewMember());
            dutyByCrewId.put(found.crewMember().id(), found);
        });

        Flight firstFlight = remaining.get(0);
        Instant earliestReport = sickness.time().plus(replacement.isPresent() ? CALL_OUT : CALL_OUT_ON_DAY_OFF);
        Instant readyAt = earliestReport.plus(travelTime(duty.crewMember(), firstFlight))
                .plus(Duty.REPORT_BEFORE_DEPARTURE);
        crewReadyByFlight.merge(firstFlight.number(), readyAt,
                (current, added) -> added.isAfter(current) ? added : current);
        return Optional.of(new ReserveCalled(sickness.time(), duty.crewMember(),
                replacement.map(Duty::crewMember), firstFlight, readyAt));
    }

    /**
     * Leaves the sick crew member only with the flights that have already departed.
     */
    private void endEarly(Duty duty, List<Flight> remaining) {
        List<Flight> flown = new ArrayList<>(duty.flights());
        flown.removeAll(remaining);
        if (flown.isEmpty()) {
            dutyByCrewId.remove(duty.crewMember().id());
        } else {
            dutyByCrewId.put(duty.crewMember().id(), new Duty(duty.crewMember(), flown, duty.reportTime()));
        }
    }

    /**
     * Finds someone who may take over the flights. The first one with the same role is preferred, so that a captain
     * only replaces a first officer when there is no other way.
     */
    private Optional<Duty> findReserve(CrewMember sick, List<Flight> flights, Instant calledAt) {
        Instant reportTime = reportTimeOfReserve(sick, flights, calledAt);
        Duty withOtherRole = null;
        for (CrewMember reserve : reserves) {
            Duty duty = new Duty(reserve, flights, reportTime);
            if (reserve.canReplace(sick) && isLegal(duty)) {
                if (reserve.role().equals(sick.role())) {
                    return Optional.of(duty);
                }
                withOtherRole = withOtherRole == null ? duty : withOtherRole;
            }
        }
        return Optional.ofNullable(withOtherRole);
    }

    /**
     * A reserve starts as late as the first flight allows, but not before the call. Travelling to it counts as duty.
     */
    private static Instant reportTimeOfReserve(CrewMember sick, List<Flight> flights, Instant calledAt) {
        Instant earliest = calledAt.plus(CALL_OUT);
        Instant planned = new Duty(sick, flights).reportTime().minus(travelTime(sick, flights.get(0)));
        return planned.isAfter(earliest) ? planned : earliest;
    }

    private boolean isLegal(Duty duty) {
        try {
            rules.check(duty);
            return true;
        } catch (LegalityException e) {
            return false;
        }
    }

    /**
     * If the flight leaves from elsewhere, the replacement first travels there from the home base as a passenger.
     */
    private static Duration travelTime(CrewMember sick, Flight flight) {
        return flight.origin().equals(sick.profile().homeBase()) ? Duration.ZERO : flight.blockTime();
    }

    /**
     * When the replacements for a flight are ready to leave, or empty if no one had to be replaced.
     */
    Optional<Instant> crewReadyAt(Flight flight) {
        return Optional.ofNullable(crewReadyByFlight.get(flight.number()));
    }

    Collection<Duty> duties() {
        return dutyByCrewId.values();
    }
}
