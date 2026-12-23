package airops.compensation;

/**
 * A set of rules that says how much an airline owes its passengers for a late or cancelled flight.
 */
public interface CompensationPolicy {

    String name();

    /**
     * The total for all passengers of the flight in euros, or 0 if the rules do not apply to it.
     */
    long amountOwedEuros(DisruptedFlight flight);
}
