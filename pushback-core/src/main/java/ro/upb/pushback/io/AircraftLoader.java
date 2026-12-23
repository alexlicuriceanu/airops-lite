package ro.upb.pushback.io;

import ro.upb.pushback.common.DataFormatException;
import ro.upb.pushback.fleet.Aircraft;
import ro.upb.pushback.fleet.AircraftFactory;

/**
 * Loads the fleet from {@code aircraft.csv}.
 */
public final class AircraftLoader extends CsvLoader<Aircraft> {

    private final AircraftFactory factory;

    public AircraftLoader(AircraftFactory factory) {
        this.factory = factory;
    }

    @Override
    protected Aircraft parse(CsvRow row) throws DataFormatException {
        return factory.create(row.get("type"), row.get("tail_number"));
    }
}
