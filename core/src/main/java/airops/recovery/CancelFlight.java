package airops.recovery;

import airops.network.DelayCause;
import airops.network.Flight;
import airops.simulation.OperationsPlan;

/**
 * A flight does not take place.
 */
public record CancelFlight(Flight flight, DelayCause cause) implements RecoveryAction {

    @Override
    public Runnable applyTo(OperationsPlan plan) {
        if (plan.isCancelled(flight)) {
            throw new IllegalStateException("Flight " + flight + " is already cancelled");
        }
        plan.cancel(flight.number(), cause);
        return () -> plan.reinstate(flight.number());
    }

    @Override
    public String toString() {
        return "cancel " + flight;
    }
}
