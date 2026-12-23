package airops.crew;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import airops.common.Repository;

/**
 * The crew of the airline on one day: those on the roster, and the others, who are in reserve.
 */
public final class CrewPlan {

    private final Repository<String, CrewMember> crew;
    private final Roster roster;
    private final List<CrewMember> reserves = new ArrayList<>();

    public CrewPlan(Repository<String, CrewMember> crew, Roster roster) {
        this.crew = crew;
        this.roster = roster;
        for (CrewMember member : crew.all()) {
            if (roster.findDuty(member.id()).isEmpty()) {
                reserves.add(member);
            }
        }
    }

    /**
     * A plan without anyone, for a simulation in which the crew does not matter.
     */
    public static CrewPlan empty() {
        return new CrewPlan(new Repository<>("crew member"), Roster.empty());
    }

    public Optional<CrewMember> findCrewMember(String id) {
        return crew.find(id);
    }

    public Roster roster() {
        return roster;
    }

    /**
     * Those without a duty, as a read-only view.
     */
    public List<CrewMember> reserves() {
        return Collections.unmodifiableList(reserves);
    }
}
