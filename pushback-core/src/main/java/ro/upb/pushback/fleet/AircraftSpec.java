package ro.upb.pushback.fleet;

import java.util.Objects;

/**
 * The figures shared by all aircraft of one type.
 *
 * @param typeCode            the type, such as "A320"
 * @param seats               the number of passenger seats
 * @param costPerBlockHour    the operating cost in euros for each hour between leaving the gate and reaching the next
 * @param fuelBurnKgPerHour   the average fuel burn in kilograms per hour
 */
public record AircraftSpec(String typeCode, int seats, int costPerBlockHour, int fuelBurnKgPerHour) {

    public AircraftSpec {
        Objects.requireNonNull(typeCode, "typeCode");
        requirePositive(seats, "seats");
        requirePositive(costPerBlockHour, "costPerBlockHour");
        requirePositive(fuelBurnKgPerHour, "fuelBurnKgPerHour");
    }

    private static void requirePositive(int value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive, but was " + value);
        }
    }
}
