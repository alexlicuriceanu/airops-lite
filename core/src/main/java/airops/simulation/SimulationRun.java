package airops.simulation;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Queue;

import airops.common.OperationsException;
import airops.crew.Duty;
import airops.fleet.Aircraft;
import airops.fleet.MaintenanceTracker;
import airops.network.CancelledFlight;
import airops.network.DelayCause;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperationsDay;

/**
 * One run of the simulation. Events wait in a queue and are handled in order of time; handling an event can add
 * new ones, which is how a late flight delays the next flight of the same aircraft.
 */
final class SimulationRun {

    private record QueuedEvent(OpsEvent event, int position) {
    }

    private record Hold(Instant until, DelayCause cause) {
    }

    /** A flight that needs the aircraft or a crew member of an earlier one. */
    private record Connection(Flight next, Duration minimumTime, DelayCause cause) {
    }

    /** How long crew members need to walk from one aircraft to another. */
    private static final Duration CREW_CHANGE = Duration.ofMinutes(30);

    /** Events at the same time are handled in the order in which they were added, but disruptions come first. */
    private static final Comparator<QueuedEvent> BY_TIME =
            Comparator.comparing((QueuedEvent queued) -> queued.event().time())
                    .thenComparing(queued -> !(queued.event() instanceof Disruption))
                    .thenComparing(QueuedEvent::position);

    private final OperationsPlan plan;
    private final MaintenanceTracker maintenance;
    private final CrewDesk crewDesk;
    private final EventBus eventBus;

    private final Queue<QueuedEvent> queue = new PriorityQueue<>(BY_TIME);
    private int queuedEvents;

    private final Map<String, FlightProgress> progressByFlight = new HashMap<>();
    private final Map<String, List<Connection>> connectionsByFlight = new HashMap<>();
    private final Map<String, AircraftStatus> statusByTailNumber = new HashMap<>();
    private final Map<String, AirportClosure> closuresByAirport = new HashMap<>();

    SimulationRun(OperationsPlan plan, MaintenanceTracker maintenance, EventBus eventBus) {
        this.plan = plan;
        this.maintenance = maintenance;
        this.crewDesk = new CrewDesk(plan);
        this.eventBus = eventBus;
    }

    SimulationResult play(Scenario scenario) throws OperationsException {
        scenario.disruptions().forEach(this::add);
        prepareFlights();

        while (!queue.isEmpty()) {
            OpsEvent event = queue.remove().event();
            handle(event);
            eventBus.publish(event);
        }
        return new SimulationResult(OperationsDay.of(plan.schedule(), outcomes()), List.copyOf(crewDesk.duties()));
    }

    private void prepareFlights() {
        plan.flightsByAircraft().forEach((aircraft, flights) -> {
            statusByTailNumber.put(aircraft.tailNumber(), new AircraftStatus(aircraft));
            for (Flight flight : flights) {
                FlightProgress progress = new FlightProgress(flight);
                plan.earliestDeparture(flight.number()).ifPresent(progress::holdUntil);
                progressByFlight.put(flight.number(), progress);
            }
            connectAircraft(aircraft, flights);
        });
        plan.duties().forEach(this::connectCrew);

        for (Flight flight : plan.flights()) {
            if (!progressOf(flight).isWaiting()) {
                add(new FlightReady(flight.scheduledDeparture().toInstant(), flight));
            }
        }
    }

    private void connectAircraft(Aircraft aircraft, List<Flight> flights) {
        for (int i = 1; i < flights.size(); i++) {
            connect(flights.get(i - 1), new Connection(flights.get(i), aircraft.minimumTurnaround(),
                    DelayCause.LATE_INCOMING_AIRCRAFT));
        }
    }

    /**
     * Crew members who stay on the same aircraft are ready when it is; those who change have to arrive first.
     */
    private void connectCrew(Duty duty) {
        progressOf(duty.firstFlight()).holdUntil(duty.reportTime().plus(Duty.REPORT_BEFORE_DEPARTURE));
        for (int i = 1; i < duty.flights().size(); i++) {
            Flight previous = plan.flight(duty.flights().get(i - 1).number());
            Flight next = plan.flight(duty.flights().get(i).number());
            if (!previous.aircraft().equals(next.aircraft())) {
                connect(previous, new Connection(next, CREW_CHANGE, DelayCause.AIRLINE));
            }
        }
    }

    private void connect(Flight previous, Connection connection) {
        connectionsByFlight.computeIfAbsent(previous.number(), number -> new ArrayList<>()).add(connection);
        progressOf(connection.next()).waitForConnection();
    }

    private List<FlightOutcome> outcomes() {
        List<FlightOutcome> outcomes = new ArrayList<>();
        for (Flight scheduled : plan.schedule().flights()) {
            Flight flight = plan.flight(scheduled.number());
            Optional<DelayCause> cancelled = plan.cancellationCause(flight);
            outcomes.add(cancelled.isPresent()
                    ? new CancelledFlight(flight, cancelled.get())
                    : progressOf(flight).toOutcome());
        }
        return outcomes;
    }

    private void add(OpsEvent event) {
        queue.add(new QueuedEvent(event, queuedEvents++));
    }

    private void handle(OpsEvent event) {
        switch (event) {
            case FlightDelay delay -> handleDelay(delay);
            case TechnicalFault fault -> handleFault(fault);
            case AirportClosure closure -> handleClosure(closure);
            case CrewSickness sickness -> handleSickness(sickness);
            case FlightReady ready -> handleReady(ready);
            case FlightHeld held -> handleHeld(held);
            case FlightDeparted departed -> handleDeparted(departed);
            case FlightApproaching approaching -> handleApproaching(approaching);
            case FlightLanded landed -> handleLanded(landed);
            case MaintenanceStarted started -> handleMaintenance(started);
            case RepairStarted started -> {
                // the aircraft is already grounded; the event only informs the listeners
            }
            case ReserveCalled called -> {
                // already arranged by the crew desk; the event only informs the listeners
            }
        }
    }

    private void handleDelay(FlightDelay delay) {
        FlightProgress progress = progressByFlight.get(delay.flightNumber());
        if (progress != null) {
            progress.announce(delay);
        }
    }

    private void handleFault(TechnicalFault fault) {
        AircraftStatus status = statusByTailNumber.get(fault.tailNumber());
        if (status != null) {
            status.needsRepair(fault.time(), fault.repairTime());
            if (!status.isFlying()) {
                add(new RepairStarted(fault.time(), status.aircraft(), fault.repairTime()));
            }
        }
    }

    private void handleClosure(AirportClosure closure) {
        closuresByAirport.merge(closure.airportCode(), closure,
                (current, added) -> added.end().isAfter(current.end()) ? added : current);
    }

    private void handleSickness(CrewSickness sickness) {
        crewDesk.replace(sickness, flight -> progressOf(flight).hasDeparted()).ifPresent(this::add);
    }

    private void handleReady(FlightReady ready) {
        Flight flight = ready.flight();
        Instant now = ready.time();

        if (maintenance.isCheckNeededBefore(flight.aircraft(), flight.blockTime())) {
            add(new MaintenanceStarted(now, flight.aircraft(), maintenance.checkDuration()));
            add(ready);
            return;
        }
        Optional<Hold> hold = findHold(flight, now);
        if (hold.isPresent()) {
            add(new FlightHeld(now, flight, hold.get().until(), hold.get().cause()));
        } else {
            add(new FlightDeparted(now, flight));
        }
    }

    /**
     * Finds what keeps the flight at the gate for the longest time, if anything does.
     */
    private Optional<Hold> findHold(Flight flight, Instant now) {
        List<Hold> holds = new ArrayList<>();
        holds.add(new Hold(statusOf(flight.aircraft()).availableFrom(), DelayCause.AIRLINE));
        crewDesk.crewReadyAt(flight).ifPresent(time -> holds.add(new Hold(time, DelayCause.AIRLINE)));

        AirportClosure atOrigin = closuresByAirport.get(flight.origin().code());
        if (atOrigin != null) {
            holds.add(new Hold(atOrigin.end(), atOrigin.cause()));
        }
        AirportClosure atDestination = closuresByAirport.get(flight.destination().code());
        if (atDestination != null) {
            // leave in time to arrive just when the airport opens again
            holds.add(new Hold(atDestination.end().minus(flight.blockTime()), atDestination.cause()));
        }
        holds.removeIf(hold -> !hold.until().isAfter(now));

        if (holds.isEmpty()) {
            return progressOf(flight).takeAnnouncedDelay()
                    .map(delay -> new Hold(now.plus(delay.extraTime()), delay.cause()))
                    .or(() -> holdByPlan(flight, now));
        }
        holds.sort(Comparator.comparing(Hold::until).reversed());
        return Optional.of(holds.get(0));
    }

    /**
     * The plan comes last, so that it is only blamed for the time that no other cause explains.
     */
    private Optional<Hold> holdByPlan(Flight flight, Instant now) {
        Instant notBefore = progressOf(flight).notBefore();
        return notBefore.isAfter(now) ? Optional.of(new Hold(notBefore, DelayCause.AIRLINE)) : Optional.empty();
    }

    private void handleHeld(FlightHeld held) {
        progressOf(held.flight()).addDelay(held.cause(), Duration.between(held.time(), held.until()));
        add(new FlightReady(held.until(), held.flight()));
    }

    private void handleDeparted(FlightDeparted departed) {
        Flight flight = departed.flight();
        progressOf(flight).departed(departed.time());
        statusOf(flight.aircraft()).takeOff();
        add(new FlightApproaching(departed.time().plus(flight.blockTime()), flight));
    }

    private void handleApproaching(FlightApproaching approaching) {
        Flight flight = approaching.flight();
        AirportClosure closure = closuresByAirport.get(flight.destination().code());
        if (closure != null && closure.end().isAfter(approaching.time())) {
            // the airport closed while the flight was in the air, so it waits above it
            progressOf(flight).addDelay(closure.cause(), Duration.between(approaching.time(), closure.end()));
            add(new FlightApproaching(closure.end(), flight));
        } else {
            add(new FlightLanded(approaching.time(), flight));
        }
    }

    private void handleLanded(FlightLanded landed) {
        Flight flight = landed.flight();
        Aircraft aircraft = flight.aircraft();
        FlightProgress progress = progressOf(flight);
        progress.landed(landed.time());
        Duration repair = statusOf(aircraft).repairAfterLanding();
        if (repair.isPositive()) {
            add(new RepairStarted(landed.time(), aircraft, repair));
        }
        statusOf(aircraft).land(landed.time());
        maintenance.recordFlight(aircraft, progress.blockTime());

        for (Connection connection : connectionsByFlight.getOrDefault(flight.number(), List.of())) {
            FlightProgress next = progressOf(connection.next());
            next.connected(landed.time().plus(connection.minimumTime()), connection.cause());
            if (!next.isWaiting()) {
                addReady(connection.next(), next);
            }
        }
    }

    private void addReady(Flight flight, FlightProgress progress) {
        Instant scheduled = flight.scheduledDeparture().toInstant();
        if (progress.readyFrom().isAfter(scheduled)) {
            progress.addDelay(progress.causeOfWaiting(), Duration.between(scheduled, progress.readyFrom()));
        }
        add(new FlightReady(progress.readyFrom(), flight));
    }

    private void handleMaintenance(MaintenanceStarted started) {
        maintenance.recordCheck(started.aircraft());
        statusOf(started.aircraft()).groundUntil(started.time().plus(started.duration()));
    }

    private FlightProgress progressOf(Flight flight) {
        return progressByFlight.get(flight.number());
    }

    private AircraftStatus statusOf(Aircraft aircraft) {
        return statusByTailNumber.get(aircraft.tailNumber());
    }
}
