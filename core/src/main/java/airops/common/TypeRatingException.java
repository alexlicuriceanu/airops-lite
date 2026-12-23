package airops.common;

/**
 * A pilot is not trained for the type of aircraft.
 */
public final class TypeRatingException extends LegalityException {

    private static final long serialVersionUID = 1L;

    public TypeRatingException(String message) {
        super(message);
    }
}
