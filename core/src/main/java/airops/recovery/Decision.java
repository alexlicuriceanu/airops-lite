package airops.recovery;

import java.time.Instant;

/**
 * A recovery plan that the airline carried out.
 *
 * @param savedEuros how much less the day was expected to cost, with what was known at the time
 */
public record Decision(Instant time, RecoveryPlan plan, long savedEuros) {
}
