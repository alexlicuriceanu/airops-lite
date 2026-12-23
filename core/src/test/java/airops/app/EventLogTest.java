package airops.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.OTP;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import airops.simulation.EventBus;
import airops.simulation.MaintenanceStarted;
import airops.simulation.RepairStarted;
import airops.simulation.TechnicalFault;

class EventLogTest {

    /** 21:30 in Bucharest. */
    private static final Instant EVENING = Instant.parse("2027-06-14T18:30:00Z");

    private final EventLog log = new EventLog(OTP.zone(), LocalDate.of(2027, 6, 14));

    @Test
    void timesOnAnotherDayShowTheirDate() {
        EventBus bus = log.eventBus();
        bus.publish(new TechnicalFault(EVENING, "YR-TSA", Duration.ofHours(1)));
        bus.publish(new MaintenanceStarted(EVENING, ATR72, Duration.ofHours(10)));

        assertEquals(List.of("  21:30  YR-TSA reports a fault in the air; the repair starts after landing",
                "  21:30  YR-TSA has its regular check until 07:30 on 2027-06-15 (600 min)"), log.takeEntries());
    }

    @Test
    void aRepairAfterLandingHasItsOwnEntry() {
        EventBus bus = log.eventBus();
        bus.publish(new TechnicalFault(EVENING, "YR-TSA", Duration.ofHours(1)));
        bus.publish(new RepairStarted(EVENING.plusSeconds(1200), ATR72, Duration.ofHours(1)));

        assertEquals(List.of("  21:30  YR-TSA reports a fault in the air; the repair starts after landing",
                "  21:50  YR-TSA has landed; the repair lasts until 22:50 (60 min)"), log.takeEntries());
    }

    @Test
    void aFaultOnTheGroundNeedsOneEntry() {
        EventBus bus = log.eventBus();
        bus.publish(new TechnicalFault(EVENING, "YR-TSA", Duration.ofHours(1)));
        bus.publish(new RepairStarted(EVENING, ATR72, Duration.ofHours(1)));

        assertEquals(List.of("  21:30  YR-TSA breaks down; the repair lasts until 22:30 (60 min)"), log.takeEntries());
    }

    @Test
    void takingTheEntriesStartsANewPage() {
        log.eventBus().publish(new TechnicalFault(EVENING, "YR-TSA", Duration.ofHours(1)));

        assertEquals(1, log.takeEntries().size());
        assertEquals(List.of(), log.takeEntries());
    }
}
