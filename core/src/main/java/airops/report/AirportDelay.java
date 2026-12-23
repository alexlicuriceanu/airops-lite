package airops.report;

import java.util.Comparator;

import airops.network.Airport;

/**
 * How late the flights leaving an airport arrived. The airport with the highest average delay comes first;
 * airports with the same average are ordered by code, so a sorted set keeps them both.
 */
public record AirportDelay(Airport airport, DelayStatistics delay) implements Comparable<AirportDelay> {

    private static final Comparator<AirportDelay> WORST_FIRST =
            Comparator.comparingDouble(AirportDelay::averageMinutes).reversed()
                    .thenComparing(entry -> entry.airport().code());

    public double averageMinutes() {
        return delay.averageMinutes();
    }

    @Override
    public int compareTo(AirportDelay other) {
        return WORST_FIRST.compare(this, other);
    }
}
