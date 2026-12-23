package airops.crew;

import java.util.Set;

/**
 * The second pilot.
 */
public final class FirstOfficer extends Pilot {

    public FirstOfficer(CrewProfile profile, Set<String> typeRatings) {
        super(profile, typeRatings);
    }

    @Override
    public String role() {
        return "First officer";
    }

    @Override
    public boolean canReplace(CrewMember other) {
        return other instanceof FirstOfficer;
    }
}
