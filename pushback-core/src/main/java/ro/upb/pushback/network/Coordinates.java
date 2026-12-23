package ro.upb.pushback.network;

/**
 * A position on Earth, in decimal degrees.
 */
public record Coordinates(double latitude, double longitude) {

    private static final double EARTH_RADIUS_KM = 6_371.0;

    public Coordinates {
        requireWithin(latitude, 90, "latitude");
        requireWithin(longitude, 180, "longitude");
    }

    private static void requireWithin(double value, double limit, String name) {
        if (!(Math.abs(value) <= limit)) {
            throw new IllegalArgumentException("%s must be between -%.0f and %.0f, but was %s"
                    .formatted(name, limit, limit, value));
        }
    }

    /**
     * The great-circle distance to another position, computed with the haversine formula.
     */
    public double distanceKmTo(Coordinates other) {
        double fromLatitude = Math.toRadians(latitude);
        double toLatitude = Math.toRadians(other.latitude);
        double sinHalfLatitude = Math.sin((toLatitude - fromLatitude) / 2);
        double sinHalfLongitude = Math.sin(Math.toRadians(other.longitude - longitude) / 2);

        double haversine = sinHalfLatitude * sinHalfLatitude
                + Math.cos(fromLatitude) * Math.cos(toLatitude) * sinHalfLongitude * sinHalfLongitude;
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1, Math.sqrt(haversine)));
    }
}
