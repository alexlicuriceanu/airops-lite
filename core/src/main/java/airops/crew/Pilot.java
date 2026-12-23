package airops.crew;

import java.util.Set;

import airops.fleet.Aircraft;

/**
 * A crew member who flies the aircraft and needs a type rating for it.
 */
public abstract sealed class Pilot extends CrewMember permits Captain, FirstOfficer {

    private final Set<String> typeRatings;

    /**
     * @param typeRatings the codes of the aircraft types the pilot may fly, such as "A320"
     */
    protected Pilot(CrewProfile profile, Set<String> typeRatings) {
        super(profile);
        this.typeRatings = Set.copyOf(typeRatings);
    }

    @Override
    public final boolean isQualifiedFor(Aircraft aircraft) {
        return typeRatings.contains(aircraft.spec().typeCode());
    }
}
