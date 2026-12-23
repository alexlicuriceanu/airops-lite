package airops.crew;

import java.util.Objects;

import airops.common.Identifiable;
import airops.fleet.Aircraft;

/**
 * Someone who works on board. The role decides which aircraft they may work on and whom they can replace.
 */
public abstract sealed class CrewMember implements Identifiable<String> permits Pilot, CabinCrew {

    private final CrewProfile profile;

    protected CrewMember(CrewProfile profile) {
        this.profile = Objects.requireNonNull(profile, "profile");
    }

    /**
     * The name of the role to show in reports.
     */
    public abstract String role();

    public abstract boolean isQualifiedFor(Aircraft aircraft);

    /**
     * Whether this crew member can do the work of the other one, apart from the qualification for the aircraft.
     */
    public abstract boolean canReplace(CrewMember other);

    @Override
    public final String id() {
        return profile.id();
    }

    public final CrewProfile profile() {
        return profile;
    }

    @Override
    public final boolean equals(Object other) {
        return other instanceof CrewMember member && id().equals(member.id());
    }

    @Override
    public final int hashCode() {
        return id().hashCode();
    }

    @Override
    public final String toString() {
        return role() + " " + profile.name() + " (" + id() + ")";
    }
}
