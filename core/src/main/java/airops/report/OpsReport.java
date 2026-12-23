package airops.report;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

import airops.fleet.Aircraft;
import airops.network.Airport;
import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;

/**
 * Reports on what happened to a group of flights, usually all flights of one day.
 * <p>
 * Delays are arrival delays. Every collection returned is read-only.
 */
public final class OpsReport {

    /**
     * A flight that arrives this late, or later, no longer counts as on time.
     */
    public static final Duration LATE_FROM = Duration.ofMinutes(15);

    private final List<FlightOutcome> outcomes;
    private final List<OperatedFlight> operated = new ArrayList<>();
    private final List<CancelledFlight> cancelled = new ArrayList<>();

    public OpsReport(Collection<? extends FlightOutcome> outcomes) {
        this.outcomes = List.copyOf(outcomes);
        for (FlightOutcome outcome : this.outcomes) {
            switch (outcome) {
                case OperatedFlight flight -> operated.add(flight);
                case CancelledFlight flight -> cancelled.add(flight);
            }
        }
    }

    /**
     * Returns a report on only the flights that meet the condition, such as
     * {@code report.only(departsFrom("OTP")).delayMinutesByCause()}.
     */
    public OpsReport only(Predicate<? super FlightOutcome> condition) {
        List<FlightOutcome> chosen = new ArrayList<>(outcomes);
        chosen.removeIf(condition.negate());
        return new OpsReport(chosen);
    }

    public int scheduledFlights() {
        return outcomes.size();
    }

    public int operatedFlights() {
        return operated.size();
    }

    public int cancelledFlights() {
        return cancelled.size();
    }

    /**
     * The number of flights that were operated and arrived less than {@link #LATE_FROM} late.
     */
    public int onTimeFlights() {
        return operatedFlights() - only(OutcomeFilters.delayedAtLeast(LATE_FROM)).operatedFlights();
    }

    /**
     * The share of scheduled flights that were on time, from 0 to 1. Cancelled flights count as not on time.
     *
     * @throws IllegalStateException if the report has no flights
     */
    public double onTimeRate() {
        if (outcomes.isEmpty()) {
            throw new IllegalStateException("There is no on-time rate without flights");
        }
        return (double) onTimeFlights() / scheduledFlights();
    }

    /**
     * The total delay for each cause, in the order of {@link DelayCause}. A cause without delays has 0 minutes.
     */
    public Map<DelayCause, Long> delayMinutesByCause() {
        Map<DelayCause, Long> minutesByCause = new EnumMap<>(DelayCause.class);
        for (DelayCause cause : DelayCause.values()) {
            minutesByCause.put(cause, 0L);
        }
        for (OperatedFlight flight : operated) {
            flight.cause().ifPresent(cause ->
                    minutesByCause.merge(cause, flight.arrivalDelay().toMinutes(), Long::sum));
        }
        return Collections.unmodifiableMap(minutesByCause);
    }

    /**
     * The delay of the flights scheduled to leave in each hour of the day, in the local time of the departure airport.
     * Hours without flights are left out.
     */
    public SortedMap<Integer, DelayStatistics> delayByDepartureHour() {
        SortedMap<Integer, DelayStatistics> delayByHour = new TreeMap<>();
        for (OperatedFlight flight : operated) {
            int hour = flight.flight().scheduledDeparture().getHour();
            delayByHour.merge(hour, DelayStatistics.of(flight), DelayStatistics::plus);
        }
        return Collections.unmodifiableSortedMap(delayByHour);
    }

    /**
     * The departure airports, from the highest to the lowest average delay.
     */
    public SortedSet<AirportDelay> airportsByDelay() {
        Map<Airport, DelayStatistics> delayByAirport = airportMap();
        for (OperatedFlight flight : operated) {
            delayByAirport.merge(flight.flight().origin(), DelayStatistics.of(flight), DelayStatistics::plus);
        }

        SortedSet<AirportDelay> ranking = new TreeSet<>();
        delayByAirport.forEach((airport, delay) -> ranking.add(new AirportDelay(airport, delay)));
        return Collections.unmodifiableSortedSet(ranking);
    }

    /**
     * The departures and arrivals that took place at each airport, in order of airport code.
     */
    public Map<Airport, Integer> movementsByAirport() {
        Map<Airport, Integer> movements = airportMap();
        for (OperatedFlight flight : operated) {
            movements.merge(flight.flight().origin(), 1, Integer::sum);
            movements.merge(flight.flight().destination(), 1, Integer::sum);
        }
        return Collections.unmodifiableMap(movements);
    }

    /**
     * How long each aircraft really flew, from gate to gate, in order of tail number.
     */
    public Map<Aircraft, Duration> blockTimeByAircraft() {
        Map<Aircraft, Duration> blockTime = new TreeMap<>(Comparator.comparing(Aircraft::tailNumber));
        for (OperatedFlight flight : operated) {
            blockTime.merge(flight.flight().aircraft(), flight.actualBlockTime(), Duration::plus);
        }
        return Collections.unmodifiableMap(blockTime);
    }

    /**
     * The cancelled flights for each reason. Reasons without cancellations are left out.
     */
    public Map<DelayCause, List<Flight>> cancellationsByCause() {
        Map<DelayCause, List<Flight>> flightsByCause = new EnumMap<>(DelayCause.class);
        for (CancelledFlight flight : cancelled) {
            flightsByCause.computeIfAbsent(flight.reason(), reason -> new ArrayList<>()).add(flight.flight());
        }
        flightsByCause.replaceAll((reason, flights) -> List.copyOf(flights));
        return Collections.unmodifiableMap(flightsByCause);
    }

    private static <V> Map<Airport, V> airportMap() {
        return new TreeMap<>(Comparator.comparing(Airport::code));
    }
}
