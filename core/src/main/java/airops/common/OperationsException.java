package airops.common;

/**
 * Base class of the checked exceptions raised by the airline's operations.
 */
public abstract sealed class OperationsException extends Exception
        permits SchedulingException, LegalityException, DuplicateEntityException, EntityNotFoundException,
        DataFormatException {

    private static final long serialVersionUID = 1L;

    protected OperationsException(String message) {
        super(message);
    }

    protected OperationsException(String message, Throwable cause) {
        super(message, cause);
    }
}
