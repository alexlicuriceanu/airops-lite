package airops.crew;

import airops.common.LegalityException;

/**
 * One rule that a duty must follow. Rules are linked into a chain with {@link #andThen(LegalityRule)}; the first
 * rule that is broken stops the chain with its own exception.
 */
@FunctionalInterface
public interface LegalityRule {

    void check(Duty duty) throws LegalityException;

    default LegalityRule andThen(LegalityRule next) {
        return duty -> {
            check(duty);
            next.check(duty);
        };
    }
}
