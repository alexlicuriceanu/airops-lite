package airops.report;

import static java.util.stream.Collectors.collectingAndThen;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingLong;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

import airops.compensation.Claim;

/**
 * Reports on what the airline owes its passengers.
 */
public final class CompensationReport {

    private final List<Claim> claims;

    public CompensationReport(Collection<Claim> claims) {
        this.claims = List.copyOf(claims);
    }

    public long totalEuros() {
        return claims.stream().mapToLong(Claim::amountEuros).sum();
    }

    /**
     * The total for each policy, in order of name. Policies under which nothing is owed are left out.
     */
    public SortedMap<String, Long> eurosByPolicy() {
        return claims.stream().collect(collectingAndThen(
                groupingBy(Claim::policyName, TreeMap::new, summingLong(Claim::amountEuros)),
                Collections::unmodifiableSortedMap));
    }

    /**
     * The number of flights for which the airline owes something.
     */
    public int flights() {
        return (int) claims.stream().map(Claim::flight).distinct().count();
    }
}
