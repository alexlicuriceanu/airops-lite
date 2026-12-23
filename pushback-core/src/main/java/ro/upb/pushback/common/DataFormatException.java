package ro.upb.pushback.common;

/**
 * A data file has a missing, malformed or invalid value. The message names the file and the line.
 */
public final class DataFormatException extends OperationsException {

    private static final long serialVersionUID = 1L;

    private final int lineNumber;

    public DataFormatException(String fileName, int lineNumber, String problem) {
        this(fileName, lineNumber, problem, null);
    }

    public DataFormatException(String fileName, int lineNumber, String problem, Throwable cause) {
        super("%s, line %d: %s".formatted(fileName, lineNumber, problem), cause);
        this.lineNumber = lineNumber;
    }

    public int lineNumber() {
        return lineNumber;
    }
}
