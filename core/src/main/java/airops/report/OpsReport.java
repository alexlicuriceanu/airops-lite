package airops.report;

import static java.util.Comparator.comparing;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.collectingAndThen;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.summingInt;
import static java.util.stream.Collectors.toCollection;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;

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

    public OpsReport(Collection<? extends FlightOutcome> outcomes) {
        this.outcomes = List.copyOf(outcomes);
    }

    /**
     * Returns a report on only the flights that meet the condition, such as
     * {@code report.only(departsFrom("OTP")).delayMinutesByCause()}.
     */
    public OpsReport only(Predicate<? super FlightOutcome> condition) {
        return new OpsReport(outcomes.stream().filter(condition).toList());
    }

    public int scheduledFlights() {
        return outcomes.size();
    }

    public int operatedFlights() {
        return (int) operated().count();
    }

    public int cancelledFlights() {
        return (int) cancelled().count();
    }

    /**
     * The number of flights that were operated and arrived less than {@link #LATE_FROM} late.
     */
    public int onTimeFlights() {
        return (int) operated().filter(OutcomeFilters.delayedAtLeast(LATE_FROM).negate()).count();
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
        return Arrays.stream(DelayCause.values())
                .collect(collectingAndThen(
                        toMap(identity(), this::delayMinutes, Long::sum, () -> new EnumMap<>(DelayCause.class)),
                        Collections::unmodifiableMap));
    }

    private long delayMinutes(DelayCause cause) {
        return operated()
                .filter(OutcomeFilters.causedBy(cause))
                .map(OperatedFlight::arrivalDelay)
                .mapToLong(Duration::toMinutes)
                .sum();
    }

    /**
     * The delay of the flights scheduled to leave in each hour of the day, in the local time of the departure airport.
     * Hours without flights are left out.
     */
    public SortedMap<Integer, DelayStatistics> delayByDepartureHour() {
        return operated().collect(collectingAndThen(
                toMap(flight -> flight.flight().scheduledDeparture().getHour(),
                        DelayStatistics::of, DelayStatistics::plus, TreeMap::new),
                Collections::unmodifiableSortedMap));
    }

    /**
     * The departure airports, from the highest to the lowest average delay.
     */
    public SortedSet<AirportDelay> airportsByDelay() {
        Map<Airport, DelayStatistics> delayByAirport = operated().collect(
                toMap(flight -> flight.flight().origin(), DelayStatistics::of, DelayStatistics::plus));

        return delayByAirport.entrySet().stream()
                .map(entry -> new AirportDelay(entry.getKey(), entry.getValue()))
                .collect(collectingAndThen(toCollection(TreeSet::new), Collections::unmodifiableSortedSet));
    }

    /**
     * The departures and arrivals that took place at each airport, in order of airport code.
     */
    public Map<Airport, Integer> movementsByAirport() {
        return operated()
                .map(OperatedFlight::flight)
                .flatMap(flight -> Stream.of(flight.origin(), flight.destination()))
                .collect(collectingAndThen(
                        groupingBy(identity(), () -> new TreeMap<>(comparing(Airport::code)), summingInt(airport -> 1)),
                        Collections::unmodifiableMap));
    }

    /**
     * How long each aircraft really flew, from gate to gate, in order of tail number.
     */
    public Map<Aircraft, Duration> blockTimeByAircraft() {
        return operated().collect(collectingAndThen(
                toMap(flight -> flight.flight().aircraft(), OperatedFlight::actualBlockTime, Duration::plus,
                        () -> new TreeMap<>(comparing(Aircraft::tailNumber))),
                Collections::unmodifiableMap));
    }

    /**
     * The cancelled flights for each reason. Reasons without cancellations are left out.
     */
    public Map<DelayCause, List<Flight>> cancellationsByCause() {
        return cancelled().collect(collectingAndThen(
                groupingBy(CancelledFlight::reason, () -> new EnumMap<>(DelayCause.class),
                        mapping(CancelledFlight::flight, toUnmodifiableList())),
                Collections::unmodifiableMap));
    }

    private Stream<OperatedFlight> operated() {
        return outcomesOfType(OperatedFlight.class);
    }

    private Stream<CancelledFlight> cancelled() {
        return outcomesOfType(CancelledFlight.class);
    }

    private <T extends FlightOutcome> Stream<T> outcomesOfType(Class<T> type) {
        return outcomes.stream().filter(type::isInstance).map(type::cast);
    }
}
