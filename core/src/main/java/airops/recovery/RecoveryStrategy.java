package airops.recovery;

import java.util.List;

/**
 * One way to look for recovery plans. Strategies only propose; the cost model decides which plan is best.
 */
@FunctionalInterface
public interface RecoveryStrategy {

    List<RecoveryPlan> propose(Situation situation);
}
