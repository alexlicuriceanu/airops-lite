package airops.crew;

import java.util.Collection;

import airops.fleet.Aircraft;

/**
 * How many people of each role work on a flight.
 *
 * @param pilots the number of pilots, captains included
 */
public record CrewComplement(int captains, int pilots, int cabinCrew) {

    private static final int SEATS_PER_CABIN_CREW = 50;

    /**
     * The smallest crew allowed: two pilots, one of them a captain, and one cabin crew for every 50 seats started.
     */
    public static CrewComplement minimumFor(Aircraft aircraft) {
        return new CrewComplement(1, 2, Math.ceilDiv(aircraft.spec().seats(), SEATS_PER_CABIN_CREW));
    }

    public static CrewComplement of(Collection<CrewMember> crew) {
        int captains = 0;
        int pilots = 0;
        int cabinCrew = 0;
        for (CrewMember member : crew) {
            switch (member) {
                case Captain captain -> {
                    captains++;
                    pilots++;
                }
                case FirstOfficer firstOfficer -> pilots++;
                case CabinCrew cabin -> cabinCrew++;
            }
        }
        return new CrewComplement(captains, pilots, cabinCrew);
    }

    public boolean covers(CrewComplement minimum) {
        return captains >= minimum.captains && pilots >= minimum.pilots && cabinCrew >= minimum.cabinCrew;
    }

    @Override
    public String toString() {
        return "%d pilots (%d of them captains) and %d cabin crew".formatted(pilots, captains, cabinCrew);
    }
}
