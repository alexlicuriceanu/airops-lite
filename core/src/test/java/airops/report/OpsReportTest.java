package airops.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.LHR;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.flight;
import static airops.fixtures.Fixtures.operated;
import static airops.report.OutcomeFilters.departsFrom;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import airops.fixtures.SmallDay;
import airops.network.DelayCause;

/**
 * Checks each report against values worked out by hand from {@link SmallDay}.
 */
class OpsReportTest {

    private final OpsReport report = new OpsReport(SmallDay.OUTCOMES);
    private final OpsReport emptyReport = new OpsReport(List.of());

    @Test
    void countsFlights() {
        assertEquals(6, report.scheduledFlights());
        assertEquals(4, report.operatedFlights());
        assertEquals(2, report.cancelledFlights());
    }

    @Test
    void onTimeMeansLessThanFifteenMinutesLate() {
        // T2 is 14 minutes late and T3 is early; T4 is exactly 15 minutes late
        assertEquals(2, report.onTimeFlights());
        assertEquals(2.0 / 6, report.onTimeRate(), 1e-9);
    }

    @Test
    void addsUpDelayMinutesByCause() {
        assertEquals(Map.of(
                DelayCause.AIRLINE, 0L,
                DelayCause.WEATHER, 20L,
                DelayCause.AIR_TRAFFIC_CONTROL, 15L,
                DelayCause.SECURITY, 0L,
                DelayCause.LATE_INCOMING_AIRCRAFT, 14L), report.delayMinutesByCause());
    }

    @Test
    void groupsDelaysByLocalDepartureHour() {
        // T4 leaves London at 10:30 local time, which is 12:30 in Bucharest
        assertEquals(Map.of(
                8, new DelayStatistics(2, 20),
                9, new DelayStatistics(1, 14),
                10, new DelayStatistics(1, 15)), report.delayByDepartureHour());
        assertEquals(List.of(8, 9, 10), List.copyOf(report.delayByDepartureHour().keySet()));
    }

    @Test
    void ranksAirportsByAverageDelay() {
        assertEquals(List.of(
                new AirportDelay(LHR, new DelayStatistics(1, 15)),
                new AirportDelay(CLJ, new DelayStatistics(1, 14)),
                new AirportDelay(OTP, new DelayStatistics(2, 20))), List.copyOf(report.airportsByDelay()));
    }

    @Test
    void theRankingKeepsAirportsWithTheSameDelay() {
        OpsReport tie = new OpsReport(List.of(
                operated(flight("T1", OTP, "08:00", CLJ, "09:00", ATR72), "08:10", "09:10", DelayCause.WEATHER),
                operated(flight("T2", LHR, "08:00", CLJ, "14:00", A320), "08:10", "14:10", DelayCause.WEATHER)));

        assertEquals(List.of("LHR", "OTP"),
                tie.airportsByDelay().stream().map(entry -> entry.airport().code()).toList());
    }

    @Test
    void countsDeparturesAndArrivalsThatTookPlace() {
        assertEquals(Map.of(OTP, 4, CLJ, 2, LHR, 2), report.movementsByAirport());
    }

    @Test
    void addsUpTheTimeEachAircraftFlew() {
        // ATR 72: 60 + 54 min; A320: 3 h 25 min to London and 3 h back
        assertEquals(Map.of(
                ATR72, Duration.ofMinutes(114),
                A320, Duration.ofMinutes(385)), report.blockTimeByAircraft());
    }

    @Test
    void groupsCancellationsByCause() {
        assertEquals(Map.of(DelayCause.AIRLINE, List.of(SmallDay.CANCELLED_OUT, SmallDay.CANCELLED_BACK)),
                report.cancellationsByCause());
    }

    @Test
    void canBeLimitedToSomeFlights() {
        OpsReport fromBase = report.only(departsFrom("OTP"));

        assertEquals(3, fromBase.scheduledFlights());
        assertEquals(1, fromBase.cancelledFlights());
        assertEquals(20, fromBase.delayMinutesByCause().get(DelayCause.WEATHER));
        assertEquals(0, fromBase.delayMinutesByCause().get(DelayCause.AIR_TRAFFIC_CONTROL));
        assertEquals(6, report.scheduledFlights());
    }

    @Test
    void anEmptyReportHasNoResults() {
        assertEquals(0, emptyReport.onTimeFlights());
        assertThrows(IllegalStateException.class, emptyReport::onTimeRate);
        assertTrue(emptyReport.delayByDepartureHour().isEmpty());
        assertTrue(emptyReport.airportsByDelay().isEmpty());
        assertTrue(emptyReport.movementsByAirport().isEmpty());
        assertTrue(emptyReport.blockTimeByAircraft().isEmpty());
        assertTrue(emptyReport.cancellationsByCause().isEmpty());
        assertEquals(0, emptyReport.delayMinutesByCause().get(DelayCause.WEATHER));
    }

    @Test
    void resultsAreReadOnly() {
        assertThrows(UnsupportedOperationException.class, () -> report.delayMinutesByCause().clear());
        assertThrows(UnsupportedOperationException.class, () -> report.delayByDepartureHour().clear());
        assertThrows(UnsupportedOperationException.class, () -> report.airportsByDelay().clear());
        assertThrows(UnsupportedOperationException.class, () -> report.movementsByAirport().clear());
        assertThrows(UnsupportedOperationException.class, () -> report.blockTimeByAircraft().clear());
        assertThrows(UnsupportedOperationException.class,
                () -> report.cancellationsByCause().get(DelayCause.AIRLINE).clear());
    }

    @Test
    void statisticsNeedAFlight() {
        assertThrows(IllegalArgumentException.class, () -> new DelayStatistics(0, 0));
    }
}
