package airops.notification;

import java.time.Duration;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;

import airops.compensation.Claim;
import airops.network.CancelledFlight;
import airops.network.Flight;
import airops.network.FlightOutcome;
import airops.network.OperatedFlight;
import airops.network.OperationsDay;

/**
 * Writes the messages to the passengers of flights that are cancelled or late.
 */
public final class DisruptionNotices {

    private static final Duration WORTH_A_MESSAGE = Duration.ofMinutes(15);

    private final ToIntFunction<Flight> passengerCount;

    public DisruptionNotices(ToIntFunction<Flight> passengerCount) {
        this.passengerCount = passengerCount;
    }

    /**
     * @param claims what the airline owes; the passengers are told that they can claim something, but not how much
     * @return one notification for each disrupted flight, in order of scheduled departure
     */
    public List<Notification> write(OperationsDay day, Collection<Claim> claims) {
        Map<String, List<String>> policiesByFlight = new HashMap<>();
        for (Claim claim : claims) {
            policiesByFlight.computeIfAbsent(claim.flight().number(), number -> new ArrayList<>())
                    .add(claim.policyName());
        }

        List<Notification> notifications = new ArrayList<>();
        for (FlightOutcome outcome : day.outcomes()) {
            Flight flight = outcome.flight();
            describe(outcome).ifPresent(news -> notifications.add(new Notification(flight.number(),
                    passengerCount.applyAsInt(flight), "Your flight %s to %s %s.%s".formatted(flight.number(),
                    flight.destination().city(), news, rights(policiesByFlight.get(flight.number()))))));
        }
        return notifications;
    }

    private static Optional<String> describe(FlightOutcome outcome) {
        return switch (outcome) {
            case CancelledFlight cancelled -> Optional.of("is cancelled");
            case OperatedFlight operated -> {
                Flight flight = operated.flight();
                Duration delay = Duration.between(flight.scheduledDeparture(), operated.actualDeparture());
                LocalTime departure = operated.actualDeparture().toLocalTime().truncatedTo(ChronoUnit.MINUTES);
                yield delay.compareTo(WORTH_A_MESSAGE) < 0
                        ? Optional.empty()
                        : Optional.of("leaves at %s instead of %s".formatted(departure,
                                flight.scheduledDeparture().toLocalTime()));
            }
        };
    }

    private static String rights(List<String> policies) {
        return policies == null ? "" : " You may be able to claim money: " + String.join(", ", policies) + ".";
    }
}
