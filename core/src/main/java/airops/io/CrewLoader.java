package airops.io;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Set;

import airops.airline.Airline;
import airops.common.DataFormatException;
import airops.common.EntityNotFoundException;
import airops.crew.CabinCrew;
import airops.crew.Captain;
import airops.crew.CrewMember;
import airops.crew.CrewProfile;
import airops.crew.FirstOfficer;
import airops.crew.LastDuty;
import airops.network.Airport;

/**
 * Loads the crew from {@code crew.csv}. The type ratings of a pilot are separated by spaces.
 */
public final class CrewLoader extends CsvLoader<CrewMember> {

    private final Airline airline;

    public CrewLoader(Airline airline) {
        this.airline = airline;
    }

    @Override
    protected CrewMember parse(CsvRow row) throws DataFormatException, EntityNotFoundException {
        LastDuty lastDuty = new LastDuty(
                row.get("last_duty_end", OffsetDateTime::parse).toInstant(),
                Duration.ofMinutes(row.get("last_duty_minutes", Long::valueOf)));
        CrewProfile profile = new CrewProfile(row.get("id"), row.get("name"),
                findAirport(row.get("home_base")), findAirport(row.get("location")), lastDuty);

        return switch (row.get("role")) {
            case "CAPTAIN" -> new Captain(profile, row.get("type_ratings", CrewLoader::splitCodes));
            case "FIRST_OFFICER" -> new FirstOfficer(profile, row.get("type_ratings", CrewLoader::splitCodes));
            case "CABIN_CREW" -> new CabinCrew(profile);
            default -> throw new IllegalArgumentException("Unknown role: " + row.get("role"));
        };
    }

    private Airport findAirport(String code) throws EntityNotFoundException {
        return airline.findAirport(code).orElseThrow(() -> new EntityNotFoundException("airport", code));
    }

    private static Set<String> splitCodes(String codes) {
        return Set.of(codes.split(" +"));
    }
}
