package airops.recovery;

import airops.simulation.OperationsPlan;

/**
 * One change to the plan of the day. Actions are commands: they are created without changing anything, and every
 * change they make can be undone.
 */
public sealed interface RecoveryAction permits MoveFlights, SwapAircraft, CancelFlight, DelayFlight,
        AssignReserveCrew {

    /**
     * Changes the plan.
     *
     * @return the undo operation; if several actions were applied, they must be undone in the opposite order
     */
    Runnable applyTo(OperationsPlan plan);
}
