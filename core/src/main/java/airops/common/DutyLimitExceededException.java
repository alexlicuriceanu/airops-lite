package airops.common;

/**
 * A crew member would be on duty for longer than the rules allow.
 */
public final class DutyLimitExceededException extends LegalityException {

    private static final long serialVersionUID = 1L;

    public DutyLimitExceededException(String message) {
        super(message);
    }
}
