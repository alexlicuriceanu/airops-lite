package airops.app;

/**
 * The user asked for something on the command line that does not exist.
 */
final class UsageException extends Exception {

    private static final long serialVersionUID = 1L;

    UsageException(String message) {
        super(message);
    }
}
