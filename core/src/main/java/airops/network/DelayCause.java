package airops.network;

/**
 * The main reason why a flight was late or cancelled, using the categories of the US Bureau of Transportation Statistics.
 */
public enum DelayCause {
    AIRLINE("Airline"),
    WEATHER("Weather"),
    AIR_TRAFFIC_CONTROL("Air traffic control"),
    SECURITY("Security"),
    LATE_INCOMING_AIRCRAFT("Late incoming aircraft");

    private final String label;

    DelayCause(String label) {
        this.label = label;
    }

    /**
     * The name to show in reports.
     */
    public String label() {
        return label;
    }
}
