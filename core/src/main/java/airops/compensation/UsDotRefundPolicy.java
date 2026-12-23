package airops.compensation;

import java.time.Duration;

import airops.network.Airport;
import airops.network.CancelledFlight;
import airops.network.Flight;
import airops.network.OperatedFlight;

/**
 * Ticket refunds under the rules of the US Department of Transportation, for flights to, from or within the US.
 * <p>
 * Passengers can ask for their money back if the flight is cancelled or arrives much later than planned, whatever
 * the cause, but only if they decide not to travel. Here everyone on a cancelled flight does, and a fixed share of
 * the passengers of a late one.
 */
public final class UsDotRefundPolicy implements CompensationPolicy {

    private static final String UNITED_STATES = "United States";
    private static final Duration LONG_DOMESTIC_DELAY = Duration.ofHours(3);
    private static final Duration LONG_INTERNATIONAL_DELAY = Duration.ofHours(6);

    private final int averageFareEuros;
    private final int percentNotTravelling;

    /**
     * @param percentNotTravelling how many of 100 passengers prefer a refund to travelling on a very late flight
     */
    public UsDotRefundPolicy(int averageFareEuros, int percentNotTravelling) {
        if (averageFareEuros < 0 || percentNotTravelling < 0 || percentNotTravelling > 100) {
            throw new IllegalArgumentException("The fare must not be negative, and the share must be 0 to 100");
        }
        this.averageFareEuros = averageFareEuros;
        this.percentNotTravelling = percentNotTravelling;
    }

    @Override
    public String name() {
        return "US DOT refund";
    }

    @Override
    public long amountOwedEuros(DisruptedFlight disrupted) {
        return (long) passengersRefunded(disrupted) * averageFareEuros;
    }

    private int passengersRefunded(DisruptedFlight disrupted) {
        Flight flight = disrupted.outcome().flight();
        if (!isInUs(flight.origin()) && !isInUs(flight.destination())) {
            return 0;
        }
        return switch (disrupted.outcome()) {
            case CancelledFlight cancelled -> disrupted.passengers();
            case OperatedFlight operated -> operated.arrivalDelay().compareTo(longDelay(flight)) >= 0
                    ? disrupted.passengers() * percentNotTravelling / 100
                    : 0;
        };
    }

    private static Duration longDelay(Flight flight) {
        boolean domestic = isInUs(flight.origin()) && isInUs(flight.destination());
        return domestic ? LONG_DOMESTIC_DELAY : LONG_INTERNATIONAL_DELAY;
    }

    private static boolean isInUs(Airport airport) {
        return airport.country().equals(UNITED_STATES);
    }
}
