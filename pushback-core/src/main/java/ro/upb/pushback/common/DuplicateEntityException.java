package ro.upb.pushback.common;

/**
 * Two entities of the same kind have the same identifier.
 */
public final class DuplicateEntityException extends OperationsException {

    private static final long serialVersionUID = 1L;

    public DuplicateEntityException(String entityName, Object id) {
        super("Duplicate " + entityName + ": " + id);
    }
}
