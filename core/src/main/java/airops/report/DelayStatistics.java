package airops.report;

import airops.network.OperatedFlight;

/**
 * The delay of a group of flights. Two groups are combined with {@link #plus(DelayStatistics)}.
 */
public record DelayStatistics(int flights, long totalMinutes) {

    public DelayStatistics {
        if (flights <= 0) {
            throw new IllegalArgumentException("Delay statistics need at least one flight");
        }
    }

    static DelayStatistics of(OperatedFlight flight) {
        return new DelayStatistics(1, flight.arrivalDelay().toMinutes());
    }

    public DelayStatistics plus(DelayStatistics other) {
        return new DelayStatistics(flights + other.flights, totalMinutes + other.totalMinutes);
    }

    public double averageMinutes() {
        return (double) totalMinutes / flights;
    }
}
