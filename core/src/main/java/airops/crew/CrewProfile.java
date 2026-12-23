package airops.crew;

import java.util.Objects;

import airops.network.Airport;

/**
 * What is known about every crew member, whatever their role.
 *
 * @param location where the crew member is at the start of the day
 */
public record CrewProfile(String id, String name, Airport homeBase, Airport location, LastDuty lastDuty) {

    public CrewProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(homeBase, "homeBase");
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(lastDuty, "lastDuty");
    }

    public boolean isAtHomeBase() {
        return location.equals(homeBase);
    }
}
