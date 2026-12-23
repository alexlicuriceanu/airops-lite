package airops.crew;

import airops.fleet.Aircraft;

/**
 * A crew member who looks after the passengers. As a simplification, cabin crew may work on every type of aircraft.
 */
public final class CabinCrew extends CrewMember {

    public CabinCrew(CrewProfile profile) {
        super(profile);
    }

    @Override
    public String role() {
        return "Cabin crew";
    }

    @Override
    public boolean isQualifiedFor(Aircraft aircraft) {
        return true;
    }

    @Override
    public boolean canReplace(CrewMember other) {
        return other instanceof CabinCrew;
    }
}
