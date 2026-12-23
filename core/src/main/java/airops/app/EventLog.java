package airops.app;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import airops.crew.CrewMember;
import airops.network.DelayCause;
import airops.simulation.AirportClosure;
import airops.simulation.EventBus;
import airops.simulation.FlightDelay;
import airops.simulation.MaintenanceStarted;
import airops.simulation.OpsEvent;
import airops.simulation.RepairStarted;
import airops.simulation.ReserveCalled;
import airops.simulation.TechnicalFault;

/**
 * Writes down, in words, what goes wrong during a simulation. All times are in one time zone.
 */
final class EventLog {

    private final ZoneId zone;
    private final LocalDate today;
    private final List<String> entries = new ArrayList<>();

    EventLog(ZoneId zone, LocalDate today) {
        this.zone = zone;
        this.today = today;
    }

    /**
     * An event bus that reports to this log.
     */
    EventBus eventBus() {
        EventBus bus = new EventBus();
        bus.subscribe(AirportClosure.class, closure -> add(closure, "%s closes until %s (%d min, %s)",
                closure.airportCode(), time(closure.end()), closure.duration().toMinutes(), label(closure.cause())));
        bus.subscribe(TechnicalFault.class, fault -> entries.add(faultInTheAir(fault.time(), fault.tailNumber())));
        bus.subscribe(RepairStarted.class, this::addRepair);
        bus.subscribe(MaintenanceStarted.class, check -> add(check, "%s has its regular check until %s (%d min)",
                check.aircraft().tailNumber(), end(check, check.duration()), check.duration().toMinutes()));
        bus.subscribe(FlightDelay.class, delay -> add(delay, "%s will need %d min more at the gate (%s)",
                delay.flightNumber(), delay.extraTime().toMinutes(), label(delay.cause())));
        bus.subscribe(ReserveCalled.class, this::addSickness);
        return bus;
    }

    /**
     * If the repair starts at the moment of the fault, the aircraft was on the ground, and one entry is enough.
     */
    private void addRepair(RepairStarted repair) {
        String tailNumber = repair.aircraft().tailNumber();
        boolean onTheGround = entries.remove(faultInTheAir(repair.time(), tailNumber));
        add(repair, "%s %s; the repair lasts until %s (%d min)", tailNumber,
                onTheGround ? "breaks down" : "has landed", end(repair, repair.duration()),
                repair.duration().toMinutes());
    }

    private String faultInTheAir(Instant time, String tailNumber) {
        return "  " + time(time) + "  " + tailNumber + " reports a fault in the air; the repair starts after landing";
    }

    private void addSickness(ReserveCalled called) {
        add(called, "%s is sick before %s", called.sick(), called.firstFlight().number());
        entries.add("         replaced by %s, ready at %s".formatted(
                called.replacement().map(CrewMember::toString).orElse("someone on a day off"),
                time(called.readyAt())));
    }

    private void add(OpsEvent event, String format, Object... values) {
        entries.add("  " + time(event.time()) + "  " + format.formatted(values));
    }

    private String end(OpsEvent event, Duration duration) {
        return time(event.time().plus(duration));
    }

    /**
     * The local time, with a note if it is not today.
     */
    String time(Instant instant) {
        ZonedDateTime local = instant.atZone(zone);
        String time = "%02d:%02d".formatted(local.getHour(), local.getMinute());
        return local.toLocalDate().equals(today) ? time : time + " on " + local.toLocalDate();
    }

    private static String label(DelayCause cause) {
        return cause.label().toLowerCase(Locale.ROOT);
    }

    /**
     * Returns everything written down since the last call, and starts a new page.
     */
    List<String> takeEntries() {
        List<String> taken = List.copyOf(entries);
        entries.clear();
        return taken;
    }
}
