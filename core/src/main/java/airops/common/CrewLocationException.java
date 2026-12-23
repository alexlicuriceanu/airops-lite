package airops.common;

/**
 * A crew member is not where a flight leaves from, or would not be back at the home base after the last one.
 */
public final class CrewLocationException extends LegalityException {

    private static final long serialVersionUID = 1L;

    public CrewLocationException(String message) {
        super(message);
    }
}
