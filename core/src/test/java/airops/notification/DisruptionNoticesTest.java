package airops.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import airops.common.OperationsException;
import airops.compensation.Claim;
import airops.fixtures.SmallDay;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperationsDay;
import airops.network.Schedule;

class DisruptionNoticesTest {

    @Test
    void passengersOfLateAndCancelledFlightsGetAMessage() throws OperationsException {
        List<Flight> flights = new ArrayList<>();
        for (FlightOutcome outcome : SmallDay.OUTCOMES) {
            flights.add(outcome.flight());
        }
        OperationsDay day = OperationsDay.of(Schedule.of(flights), SmallDay.OUTCOMES);
        List<Claim> claims = List.of(new Claim(SmallDay.CANCELLED_OUT, "EU261", 100, 25_000),
                new Claim(SmallDay.CANCELLED_OUT, "Other rule", 100, 1_000));

        // T3 leaves on time
        assertEquals(List.of(
                new Notification("T1", 100, "Your flight T1 to CLJ City leaves at 08:20 instead of 08:00."),
                new Notification("T2", 100, "Your flight T2 to OTP City leaves at 09:50 instead of 09:30."),
                new Notification("T5", 100, "Your flight T5 to CLJ City is cancelled."
                        + " You may be able to claim money: EU261, Other rule."),
                new Notification("T4", 100, "Your flight T4 to OTP City leaves at 10:45 instead of 10:30."),
                new Notification("T6", 100, "Your flight T6 to OTP City is cancelled.")),
                new DisruptionNotices(flight -> 100).write(day, claims));
    }
}
