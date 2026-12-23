package airops.recovery;

import java.util.List;

/**
 * A proposal to recover from a disruption: actions that belong together, in the order in which to apply them.
 */
public record RecoveryPlan(List<RecoveryAction> actions) {

    /** To change nothing and wait. */
    public static final RecoveryPlan ACCEPT_THE_DELAY = new RecoveryPlan(List.of());

    public RecoveryPlan {
        actions = List.copyOf(actions);
    }
}
