package airops.common;

/**
 * A crew member has not rested long enough since the last duty.
 */
public final class InsufficientRestException extends LegalityException {

    private static final long serialVersionUID = 1L;

    public InsufficientRestException(String message) {
        super(message);
    }
}
