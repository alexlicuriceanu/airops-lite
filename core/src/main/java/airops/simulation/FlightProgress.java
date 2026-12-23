package airops.simulation;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.OperatedFlight;

/**
 * What has happened to one flight so far in the simulation.
 */
final class FlightProgress {

    private final Flight flight;
    private final Map<DelayCause, Duration> delays = new EnumMap<>(DelayCause.class);
    private final Deque<FlightDelay> announcedDelays = new ArrayDeque<>();
    private int connectionsToCome;
    private Instant readyFrom;
    private DelayCause causeOfWaiting = DelayCause.LATE_INCOMING_AIRCRAFT;
    private Instant notBefore = Instant.MIN;
    private Instant departure;
    private Instant arrival;

    FlightProgress(Flight flight) {
        this.flight = flight;
        this.readyFrom = flight.scheduledDeparture().toInstant();
    }

    /**
     * The flight cannot leave before the aircraft or crew of another flight has arrived.
     */
    void waitForConnection() {
        connectionsToCome++;
    }

    void connected(Instant time, DelayCause cause) {
        connectionsToCome--;
        if (time.isAfter(readyFrom)) {
            readyFrom = time;
            causeOfWaiting = cause;
        }
    }

    boolean isWaiting() {
        return connectionsToCome > 0;
    }

    /**
     * When aircraft and crew are ready, but not before the scheduled departure.
     */
    Instant readyFrom() {
        return readyFrom;
    }

    DelayCause causeOfWaiting() {
        return causeOfWaiting;
    }

    void holdUntil(Instant time) {
        if (time.isAfter(notBefore)) {
            notBefore = time;
        }
    }

    /**
     * The time before which the plan does not let the flight leave.
     */
    Instant notBefore() {
        return notBefore;
    }

    void announce(FlightDelay delay) {
        announcedDelays.add(delay);
    }

    Optional<FlightDelay> takeAnnouncedDelay() {
        return Optional.ofNullable(announcedDelays.poll());
    }

    void addDelay(DelayCause cause, Duration duration) {
        delays.merge(cause, duration, Duration::plus);
    }

    boolean hasDeparted() {
        return departure != null;
    }

    void departed(Instant time) {
        departure = time;
    }

    void landed(Instant time) {
        arrival = time;
    }

    Duration blockTime() {
        return Duration.between(departure, arrival);
    }

    OperatedFlight toOutcome() {
        return new OperatedFlight(flight, departure.atZone(flight.origin().zone()),
                arrival.atZone(flight.destination().zone()), mainCause());
    }

    /**
     * The cause that cost the flight the most time.
     */
    private Optional<DelayCause> mainCause() {
        return delays.isEmpty()
                ? Optional.empty()
                : Optional.of(Collections.max(delays.entrySet(), Map.Entry.comparingByValue()).getKey());
    }
}
