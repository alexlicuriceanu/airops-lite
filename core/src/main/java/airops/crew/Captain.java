package airops.crew;

import java.util.Set;

/**
 * The pilot in command. A captain can also take the seat of a first officer.
 */
public final class Captain extends Pilot {

    public Captain(CrewProfile profile, Set<String> typeRatings) {
        super(profile, typeRatings);
    }

    @Override
    public String role() {
        return "Captain";
    }

    @Override
    public boolean canReplace(CrewMember other) {
        return other instanceof Pilot;
    }
}
