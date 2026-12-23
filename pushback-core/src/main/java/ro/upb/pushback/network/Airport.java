package ro.upb.pushback.network;

import java.time.Duration;
import java.time.ZoneId;
import java.util.Objects;
import java.util.regex.Pattern;

import ro.upb.pushback.common.Identifiable;

/**
 * An airport, identified by its IATA code.
 *
 * @param minimumConnection the shortest time in which a passenger can change flights here
 */
public record Airport(String code, String name, String city, String country, Region region, ZoneId zone,
                      Coordinates coordinates, Duration minimumConnection) implements Identifiable<String> {

    private static final Pattern IATA_CODE = Pattern.compile("[A-Z]{3}");

    public Airport {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(city, "city");
        Objects.requireNonNull(country, "country");
        Objects.requireNonNull(region, "region");
        Objects.requireNonNull(zone, "zone");
        Objects.requireNonNull(coordinates, "coordinates");
        if (!IATA_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("An airport code must be three capital letters, but was " + code);
        }
        if (minimumConnection.isNegative()) {
            throw new IllegalArgumentException("The minimum connection time cannot be negative");
        }
    }

    @Override
    public String id() {
        return code;
    }

    public boolean isInEu() {
        return region == Region.EU;
    }

    @Override
    public String toString() {
        return code;
    }
}
