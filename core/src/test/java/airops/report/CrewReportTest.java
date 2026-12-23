package airops.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.captain;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import airops.common.OperationsException;
import airops.crew.CrewMember;
import airops.crew.Duty;
import airops.fixtures.SmallDay;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperationsDay;
import airops.network.Schedule;

/**
 * Duty times on the small day: the crew to Cluj ends at 10:44 and the crew to London at 15:45.
 */
class CrewReportTest {

    private static final CrewMember CAPTAIN = captain("C1", "ATR72");
    private static final CrewMember EARLY = cabinCrew("K1");
    private static final CrewMember CALLED_IN_AT_NIGHT = cabinCrew("K2");
    private static final CrewMember NOT_NEEDED = cabinCrew("K3");

    private OperationsDay day;
    private CrewReport report;

    @BeforeEach
    void createReport() throws OperationsException {
        List<Flight> flights = new ArrayList<>();
        for (FlightOutcome outcome : SmallDay.OUTCOMES) {
            flights.add(outcome.flight());
        }
        day = OperationsDay.of(Schedule.of(flights), SmallDay.OUTCOMES);

        List<Flight> cluj = List.of(SmallDay.TO_CLUJ.flight(), SmallDay.FROM_CLUJ.flight());
        List<Flight> london = List.of(SmallDay.TO_LONDON.flight(), SmallDay.FROM_LONDON.flight());
        report = new CrewReport(List.of(
                new Duty(CAPTAIN, cluj),
                new Duty(EARLY, london),
                new Duty(CALLED_IN_AT_NIGHT, london, Instant.parse("2027-06-14T01:00:00Z")),
                new Duty(NOT_NEEDED, List.of(SmallDay.CANCELLED_OUT, SmallDay.CANCELLED_BACK))), day);
    }

    @Test
    void listsTheLongestDutiesFirst() {
        // from 04:00 at night, two flights may take 11 hours
        assertEquals(List.of(
                new DutyTime(CALLED_IN_AT_NIGHT, Duration.ofMinutes(11 * 60 + 45), Duration.ofHours(11)),
                new DutyTime(EARLY, Duration.ofMinutes(8 * 60 + 45), Duration.ofHours(13)),
                new DutyTime(CAPTAIN, Duration.ofMinutes(3 * 60 + 44), Duration.ofHours(13))), report.dutyTimes());
    }

    @Test
    void findsThoseWhoWorkedTooLong() {
        assertEquals(1, report.overLimit().size());
        assertEquals(CALLED_IN_AT_NIGHT, report.overLimit().get(0).crewMember());
    }

    @Test
    void averagesTheDutiesOfEachRole() {
        assertEquals(Map.of("Cabin crew", Duration.ofMinutes(10 * 60 + 15), "Captain", Duration.ofMinutes(224)),
                report.averageByRole());
        assertEquals("Cabin crew", report.averageByRole().firstKey());
        assertThrows(UnsupportedOperationException.class, () -> report.averageByRole().clear());
    }

    @Test
    void printsTheReport() {
        assertEquals(List.of(
                "  Average duty: cabin crew 10 h 15 min, captain 3 h 44 min",
                "  Crew over their duty limit: 1",
                "    longest: Cabin crew Name K2 (K2), 11 h 45 min instead of 11 h 00 min"), print(report));
    }

    @Test
    void printsNoLongestDutyWhenEveryoneIsWithinTheLimit() {
        CrewReport legal = new CrewReport(List.of(new Duty(CAPTAIN, List.of(SmallDay.TO_CLUJ.flight()))), day);

        assertEquals(List.of("  Average duty: captain 2 h 20 min", "  Crew over their duty limit: 0"), print(legal));
    }

    private static List<String> print(CrewReport report) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        new CrewReportPrinter(new PrintStream(buffer, true, StandardCharsets.UTF_8)).print(report);
        return buffer.toString(StandardCharsets.UTF_8).lines().toList();
    }
}
