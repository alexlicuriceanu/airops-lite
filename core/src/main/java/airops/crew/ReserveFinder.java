package airops.crew;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import airops.common.LegalityException;
import airops.network.Flight;

/**
 * Looks for someone in reserve who may take over the flights of another crew member.
 */
public final class ReserveFinder {

    private static final LegalityRule RULES = LegalityRules.forReserve();

    private ReserveFinder() {
        // static methods only
    }

    /**
     * Finds the first one with the same role, so that a captain only replaces a first officer when there is no
     * other way.
     *
     * @return the duty of the replacement, or empty if no one may take over
     */
    public static Optional<Duty> find(List<CrewMember> reserves, CrewMember replaced, List<Flight> flights,
                                      Instant reportTime) {
        Duty withOtherRole = null;
        for (CrewMember reserve : reserves) {
            Duty duty = new Duty(reserve, flights, reportTime);
            if (reserve.canReplace(replaced) && isLegal(duty)) {
                if (reserve.role().equals(replaced.role())) {
                    return Optional.of(duty);
                }
                withOtherRole = withOtherRole == null ? duty : withOtherRole;
            }
        }
        return Optional.ofNullable(withOtherRole);
    }

    private static boolean isLegal(Duty duty) {
        try {
            RULES.check(duty);
            return true;
        } catch (LegalityException e) {
            return false;
        }
    }
}
