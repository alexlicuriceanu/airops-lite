package ro.upb.pushback.network;

/**
 * A directed connection between two different airports.
 */
public record Route(Airport origin, Airport destination) {

    public Route {
        if (origin.equals(destination)) {
            throw new IllegalArgumentException("A route needs two different airports, but both are " + origin);
        }
    }

    public double distanceKm() {
        return origin.coordinates().distanceKmTo(destination.coordinates());
    }

    public boolean isWithinEu() {
        return origin.isInEu() && destination.isInEu();
    }

    @Override
    public String toString() {
        return origin + "-" + destination;
    }
}
