package airops.fixtures;

import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.CLJ;
import static airops.fixtures.Fixtures.LHR;
import static airops.fixtures.Fixtures.OTP;
import static airops.fixtures.Fixtures.flight;
import static airops.fixtures.Fixtures.operated;

import java.util.List;

import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;

/**
 * A day of six flights, small enough to work out every report by hand.
 */
public final class SmallDay {

    public static final Flight CANCELLED_OUT = flight("T5", OTP, "12:00", CLJ, "13:00", ATR72);
    public static final Flight CANCELLED_BACK = flight("T6", CLJ, "14:00", OTP, "15:00", ATR72);

    /** 20 minutes late. */
    public static final OperatedFlight TO_CLUJ =
            operated(flight("T1", OTP, "08:00", CLJ, "09:00", ATR72), "08:20", "09:20", DelayCause.WEATHER);
    /** 14 minutes late, so still on time. */
    public static final OperatedFlight FROM_CLUJ =
            operated(flight("T2", CLJ, "09:30", OTP, "10:30", ATR72), "09:50", "10:44", DelayCause.LATE_INCOMING_AIRCRAFT);
    /** 5 minutes early. */
    public static final OperatedFlight TO_LONDON =
            operated(flight("T3", OTP, "08:00", LHR, "09:30", A320), "08:00", "09:25", null);
    /** 15 minutes late, so no longer on time. */
    public static final OperatedFlight FROM_LONDON =
            operated(flight("T4", LHR, "10:30", OTP, "15:30", A320), "10:45", "15:45", DelayCause.AIR_TRAFFIC_CONTROL);

    public static final List<FlightOutcome> OUTCOMES = List.of(TO_CLUJ, FROM_CLUJ, TO_LONDON, FROM_LONDON,
            new CancelledFlight(CANCELLED_OUT, DelayCause.AIRLINE),
            new CancelledFlight(CANCELLED_BACK, DelayCause.AIRLINE));

    private SmallDay() {
        // constants only
    }
}
