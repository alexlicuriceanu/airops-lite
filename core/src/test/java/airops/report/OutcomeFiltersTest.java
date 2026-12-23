package airops.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static airops.report.OutcomeFilters.arrivesAt;
import static airops.report.OutcomeFilters.cancelled;
import static airops.report.OutcomeFilters.causedBy;
import static airops.report.OutcomeFilters.delayedAtLeast;
import static airops.report.OutcomeFilters.departsFrom;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import airops.fixtures.SmallDay;
import airops.network.DelayCause;
import airops.network.FlightOutcome;

class OutcomeFiltersTest {

    @Test
    void chooseByAirport() {
        assertEquals(List.of("T1", "T3", "T5"), numbersOf(departsFrom("OTP")));
        assertEquals(List.of("T3"), numbersOf(arrivesAt("LHR")));
    }

    @Test
    void chooseByDelayIncludingTheLimit() {
        assertEquals(List.of("T1", "T4"), numbersOf(delayedAtLeast(Duration.ofMinutes(15))));
        assertEquals(List.of("T1"), numbersOf(delayedAtLeast(Duration.ofMinutes(16))));
    }

    @Test
    void chooseByCancellationAndCause() {
        assertEquals(List.of("T5", "T6"), numbersOf(cancelled()));
        assertEquals(List.of("T5", "T6"), numbersOf(causedBy(DelayCause.AIRLINE)));
        assertEquals(List.of("T1"), numbersOf(causedBy(DelayCause.WEATHER)));
    }

    @Test
    void canBeCombined() {
        assertEquals(List.of("T1", "T3"), numbersOf(departsFrom("OTP").and(cancelled().negate())));
        assertEquals(List.of("T1", "T3", "T5", "T6"), numbersOf(departsFrom("OTP").or(cancelled())));
    }

    private static List<String> numbersOf(Predicate<FlightOutcome> filter) {
        List<String> numbers = new ArrayList<>();
        for (FlightOutcome outcome : SmallDay.OUTCOMES) {
            if (filter.test(outcome)) {
                numbers.add(outcome.flight().number());
            }
        }
        return numbers;
    }
}
