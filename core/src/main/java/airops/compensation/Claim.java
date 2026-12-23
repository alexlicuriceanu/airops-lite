package airops.compensation;

import airops.network.Flight;

/**
 * What the airline owes the passengers of one flight under one policy.
 */
public record Claim(Flight flight, String policyName, int passengers, long amountEuros) {
}
