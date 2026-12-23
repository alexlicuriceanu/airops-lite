package airops.common;

/**
 * A flight has too few pilots or cabin crew.
 */
public final class IncompleteCrewException extends LegalityException {

    private static final long serialVersionUID = 1L;

    public IncompleteCrewException(String message) {
        super(message);
    }
}
