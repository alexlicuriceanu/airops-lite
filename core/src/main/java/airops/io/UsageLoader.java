package airops.io;

import java.time.Duration;

import airops.airline.Airline;
import airops.common.DataFormatException;
import airops.common.EntityNotFoundException;
import airops.fleet.AircraftUsage;

/**
 * Loads how much each aircraft has flown since its last check from {@code maintenance.csv}.
 */
public final class UsageLoader extends CsvLoader<AircraftUsage> {

    private final Airline airline;

    public UsageLoader(Airline airline) {
        this.airline = airline;
    }

    @Override
    protected AircraftUsage parse(CsvRow row) throws DataFormatException, EntityNotFoundException {
        String tailNumber = row.get("tail_number");
        return new AircraftUsage(
                airline.findAircraft(tailNumber).orElseThrow(() -> new EntityNotFoundException("aircraft", tailNumber)),
                Duration.ofHours(row.get("hours_since_check", Long::valueOf)),
                row.get("cycles_since_check", Integer::valueOf));
    }
}
