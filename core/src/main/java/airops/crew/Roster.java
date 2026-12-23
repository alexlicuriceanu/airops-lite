package airops.crew;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import airops.common.DuplicateEntityException;
import airops.common.IncompleteCrewException;
import airops.common.LegalityException;
import airops.network.Flight;
import airops.network.Schedule;

/**
 * Who works on which flight. A roster can only be created if every duty is legal and every flight has a full crew.
 */
public final class Roster {

    private final Map<String, Duty> dutyByCrewId;

    private Roster(Map<String, Duty> dutyByCrewId) {
        this.dutyByCrewId = dutyByCrewId;
    }

    /**
     * A roster without anyone, for a simulation in which the crew does not matter.
     */
    public static Roster empty() {
        return new Roster(Map.of());
    }

    /**
     * @throws LegalityException        if a duty breaks a rule, or a flight has too few crew members
     * @throws DuplicateEntityException if someone has two duties
     */
    public static Roster of(Schedule schedule, Collection<Duty> duties)
            throws LegalityException, DuplicateEntityException {
        LegalityRule rules = LegalityRules.forPlannedDuty();
        Map<String, Duty> dutyByCrewId = new LinkedHashMap<>();
        for (Duty duty : duties) {
            rules.check(duty);
            if (dutyByCrewId.putIfAbsent(duty.crewMember().id(), duty) != null) {
                throw new DuplicateEntityException("duty of crew member", duty.crewMember().id());
            }
        }
        checkEveryFlightIsCrewed(schedule, duties);
        return new Roster(dutyByCrewId);
    }

    private static void checkEveryFlightIsCrewed(Schedule schedule, Collection<Duty> duties)
            throws IncompleteCrewException {
        Map<String, List<CrewMember>> crewByFlight = new HashMap<>();
        for (Duty duty : duties) {
            for (Flight flight : duty.flights()) {
                crewByFlight.computeIfAbsent(flight.number(), number -> new ArrayList<>()).add(duty.crewMember());
            }
        }

        for (Flight flight : schedule.flights()) {
            CrewComplement minimum = CrewComplement.minimumFor(flight.aircraft());
            CrewComplement actual = CrewComplement.of(crewByFlight.getOrDefault(flight.number(), List.of()));
            if (!actual.covers(minimum)) {
                throw new IncompleteCrewException("Flight %s has %s, but needs %s"
                        .formatted(flight.number(), actual, minimum));
            }
        }
    }

    /**
     * All duties, as a read-only view.
     */
    public Collection<Duty> duties() {
        return Collections.unmodifiableCollection(dutyByCrewId.values());
    }

    public Optional<Duty> findDuty(String crewId) {
        return Optional.ofNullable(dutyByCrewId.get(crewId));
    }
}
