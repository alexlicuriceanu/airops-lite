package airops.report;

import static java.util.Comparator.comparing;
import static java.util.Comparator.naturalOrder;
import static java.util.stream.Collectors.averagingLong;
import static java.util.stream.Collectors.collectingAndThen;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toUnmodifiableMap;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

import airops.crew.Duty;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.network.OperationsDay;

/**
 * Reports on how long the crew worked. Someone whose flights were all cancelled is left out.
 */
public final class CrewReport {

    private final List<DutyTime> dutyTimes;

    public CrewReport(Collection<Duty> duties, OperationsDay day) {
        Map<String, Instant> arrivalByFlight = day.outcomes().stream()
                .filter(OperatedFlight.class::isInstance)
                .map(OperatedFlight.class::cast)
                .collect(toUnmodifiableMap(FlightOutcome::id, flight -> flight.actualArrival().toInstant()));

        this.dutyTimes = duties.stream()
                .flatMap(duty -> dutyTime(duty, arrivalByFlight).stream())
                .sorted(comparing(DutyTime::actual).reversed().thenComparing(time -> time.crewMember().id()))
                .toList();
    }

    private static Optional<DutyTime> dutyTime(Duty duty, Map<String, Instant> arrivalByFlight) {
        return duty.flights().stream()
                .flatMap(flight -> Stream.ofNullable(arrivalByFlight.get(flight.number())))
                .max(naturalOrder())
                .map(end -> new DutyTime(duty.crewMember(), Duration.between(duty.reportTime(), end),
                        duty.maximumLength()));
    }

    /**
     * Everyone who worked, from the longest to the shortest duty.
     */
    public List<DutyTime> dutyTimes() {
        return dutyTimes;
    }

    /**
     * Those who worked for longer than the rules allow because their flights were late.
     */
    public List<DutyTime> overLimit() {
        return dutyTimes.stream().filter(DutyTime::isOverLimit).toList();
    }

    /**
     * The average duty for each role, in order of the name of the role.
     */
    public SortedMap<String, Duration> averageByRole() {
        SortedMap<String, Duration> averages = dutyTimes.stream().collect(groupingBy(
                time -> time.crewMember().role(), TreeMap::new,
                collectingAndThen(averagingLong(time -> time.actual().toMinutes()),
                        minutes -> Duration.ofMinutes(Math.round(minutes)))));
        return Collections.unmodifiableSortedMap(averages);
    }
}
