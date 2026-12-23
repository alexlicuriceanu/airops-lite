package airops.common;

/**
 * A crew assignment breaks one of the rules that keep flying safe.
 */
public abstract sealed class LegalityException extends OperationsException
        permits TypeRatingException, InsufficientRestException, DutyLimitExceededException, CrewLocationException,
        IncompleteCrewException {

    private static final long serialVersionUID = 1L;

    protected LegalityException(String message) {
        super(message);
    }
}
