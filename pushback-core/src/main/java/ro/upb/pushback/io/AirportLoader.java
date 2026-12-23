package ro.upb.pushback.io;

import java.time.Duration;
import java.time.ZoneId;

import ro.upb.pushback.common.DataFormatException;
import ro.upb.pushback.network.Airport;
import ro.upb.pushback.network.Coordinates;
import ro.upb.pushback.network.Region;

/**
 * Loads airports from {@code airports.csv}.
 */
public final class AirportLoader extends CsvLoader<Airport> {

    @Override
    protected Airport parse(CsvRow row) throws DataFormatException {
        Coordinates coordinates = new Coordinates(
                row.get("latitude", Double::valueOf),
                row.get("longitude", Double::valueOf));
        return new Airport(
                row.get("code"),
                row.get("name"),
                row.get("city"),
                row.get("country"),
                row.get("region", Region::valueOf),
                row.get("time_zone", ZoneId::of),
                coordinates,
                Duration.ofMinutes(row.get("min_connection_minutes", Long::valueOf)));
    }
}
