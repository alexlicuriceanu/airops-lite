package airops.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import airops.network.DelayCause;

class DisruptionTest {

    private static final Instant NOW = Instant.parse("2027-06-14T06:00:00Z");

    @Test
    void aClosureEndsAfterItsDuration() {
        assertEquals(Instant.parse("2027-06-14T07:30:00Z"),
                new AirportClosure(NOW, "OTP", Duration.ofMinutes(90), DelayCause.WEATHER).end());
    }

    @Test
    void disruptionsMustLastSomeTime() {
        assertThrows(IllegalArgumentException.class,
                () -> new AirportClosure(NOW, "OTP", Duration.ZERO, DelayCause.WEATHER));
        assertThrows(IllegalArgumentException.class,
                () -> new TechnicalFault(NOW, "YR-TSA", Duration.ofMinutes(-5)));
        assertThrows(IllegalArgumentException.class,
                () -> new FlightDelay(NOW, "T1", Duration.ZERO, DelayCause.AIRLINE));
    }
}
