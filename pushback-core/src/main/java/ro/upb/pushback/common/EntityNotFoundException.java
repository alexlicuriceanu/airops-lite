package ro.upb.pushback.common;

/**
 * No entity has the requested identifier.
 */
public final class EntityNotFoundException extends OperationsException {

    private static final long serialVersionUID = 1L;

    public EntityNotFoundException(String entityName, Object id) {
        super("Unknown " + entityName + ": " + id);
    }
}
