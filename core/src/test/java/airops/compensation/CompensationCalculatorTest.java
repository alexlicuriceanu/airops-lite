package airops.compensation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.flight;
import static airops.fixtures.Fixtures.operated;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import airops.common.OperationsException;
import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperationsDay;
import airops.network.Schedule;
import airops.report.CompensationReport;

class CompensationCalculatorTest {

    private static final Flight OUT = flight("T1", OTP, "08:00", CLJ, "09:00", ATR72);
    private static final Flight BACK = flight("T2", CLJ, "09:40", OTP, "10:40", ATR72);

    private final CompensationCalculator eu261 = new CompensationCalculator(List.of(new Eu261Policy()), flight -> 10);

    @Test
    void theReasonOfAKnockOnDelayIsTheOneOfTheFirstDelay() throws OperationsException {
        assertTrue(claims(lateOut(DelayCause.WEATHER), lateBack()).isEmpty());
        assertEquals(List.of(new Claim(OUT, "EU261", 10, 2_500), new Claim(BACK, "EU261", 10, 2_500)),
                claims(lateOut(DelayCause.AIRLINE), lateBack()));
    }

    @Test
    void theAirlineAnswersForAnUnexplainedLateAircraft() throws OperationsException {
        assertEquals(List.of(new Claim(BACK, "EU261", 10, 2_500)),
                claims(operated(OUT, "08:00", "09:00", null), lateBack()));
    }

    @Test
    void cancelledFlightsAreIncluded() throws OperationsException {
        assertEquals(2, claims(new CancelledFlight(OUT, DelayCause.AIRLINE),
                new CancelledFlight(BACK, DelayCause.AIRLINE)).size());
    }

    @Test
    void aFlightCanHaveAClaimUnderEachPolicy() throws OperationsException {
        CompensationPolicy voucher = new CompensationPolicy() {
            @Override
            public String name() {
                return "Voucher";
            }

            @Override
            public long amountOwedEuros(DisruptedFlight flight) {
                return 5L * flight.passengers();
            }
        };
        CompensationCalculator both = new CompensationCalculator(List.of(new Eu261Policy(), voucher), flight -> 10);

        CompensationReport report = new CompensationReport(
                both.claimsFor(day(lateOut(DelayCause.AIRLINE), lateBack())));

        assertEquals(Map.of("EU261", 5_000L, "Voucher", 100L), report.eurosByPolicy());
        assertEquals(5_100, report.totalEuros());
        assertEquals(2, report.flights());
    }

    @Test
    void anEmptyReportOwesNothing() {
        CompensationReport report = new CompensationReport(List.of());

        assertEquals(0, report.totalEuros());
        assertEquals(0, report.flights());
        assertTrue(report.eurosByPolicy().isEmpty());
    }

    private static FlightOutcome lateOut(DelayCause cause) {
        return operated(OUT, "11:10", "12:10", cause);
    }

    private static FlightOutcome lateBack() {
        return operated(BACK, "12:40", "13:40", DelayCause.LATE_INCOMING_AIRCRAFT);
    }

    private List<Claim> claims(FlightOutcome... outcomes) throws OperationsException {
        return new ArrayList<>(eu261.claimsFor(day(outcomes)));
    }

    private static OperationsDay day(FlightOutcome... outcomes) throws OperationsException {
        return OperationsDay.of(Schedule.of(List.of(OUT, BACK)), List.of(outcomes));
    }
}
