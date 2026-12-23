package ro.upb.pushback.common;

/**
 * The flights given to an aircraft cannot be flown as planned.
 */
public abstract sealed class SchedulingException extends OperationsException
        permits TurnaroundTooShortException, DisconnectedRotationException {

    private static final long serialVersionUID = 1L;

    protected SchedulingException(String message) {
        super(message);
    }
}
