package airops.crew;

import java.time.Duration;
import java.time.LocalTime;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * The longest flight duty period of a rested crew member without extensions, from the EU rules on flight time
 * (ORO.FTL.205, table 2).
 */
public final class DutyLimits {

    private static final int FLIGHTS_WITHOUT_REDUCTION = 2;
    private static final Duration REDUCTION_PER_FLIGHT = Duration.ofMinutes(30);
    private static final Duration LOWEST_LIMIT = Duration.ofHours(9);

    /** The limit for one or two flights, from each start time until the next one in the table. */
    private static final NavigableMap<LocalTime, Duration> LIMIT_BY_START = new TreeMap<>();

    static {
        startingFrom(0, 0, 11, 0);
        startingFrom(5, 0, 12, 0);
        startingFrom(5, 15, 12, 15);
        startingFrom(5, 30, 12, 30);
        startingFrom(5, 45, 12, 45);
        startingFrom(6, 0, 13, 0);
        startingFrom(13, 30, 12, 45);
        startingFrom(14, 0, 12, 30);
        startingFrom(14, 30, 12, 15);
        startingFrom(15, 0, 12, 0);
        startingFrom(15, 30, 11, 45);
        startingFrom(16, 0, 11, 30);
        startingFrom(16, 30, 11, 15);
        startingFrom(17, 0, 11, 0);
    }

    private DutyLimits() {
        // static methods only
    }

    private static void startingFrom(int hour, int minute, int limitHours, int limitMinutes) {
        LIMIT_BY_START.put(LocalTime.of(hour, minute), Duration.ofHours(limitHours).plusMinutes(limitMinutes));
    }

    /**
     * @param start   when the duty starts, in the local time of the home base
     * @param flights the number of flights; from the third on, each one takes 30 minutes off the limit
     */
    public static Duration maximumFlightDutyPeriod(LocalTime start, int flights) {
        int reductions = Math.max(0, flights - FLIGHTS_WITHOUT_REDUCTION);
        Duration limit = LIMIT_BY_START.floorEntry(start).getValue()
                .minus(REDUCTION_PER_FLIGHT.multipliedBy(reductions));
        return limit.compareTo(LOWEST_LIMIT) < 0 ? LOWEST_LIMIT : limit;
    }
}
