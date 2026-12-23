package ro.upb.pushback.io;

import java.time.DateTimeException;
import java.util.Map;
import java.util.function.Function;

import ro.upb.pushback.common.DataFormatException;

/**
 * One line of a CSV file, with its values looked up by column name.
 */
public final class CsvRow {

    private final String fileName;
    private final int lineNumber;
    private final Map<String, String> valuesByColumn;

    CsvRow(String fileName, int lineNumber, Map<String, String> valuesByColumn) {
        this.fileName = fileName;
        this.lineNumber = lineNumber;
        this.valuesByColumn = Map.copyOf(valuesByColumn);
    }

    /**
     * @throws DataFormatException if the column does not exist or has no value on this line
     */
    public String get(String column) throws DataFormatException {
        String value = valuesByColumn.get(column);
        if (value == null) {
            throw error("there is no column named " + column, null);
        }
        if (value.isEmpty()) {
            throw error("the value of " + column + " is missing", null);
        }
        return value;
    }

    /**
     * Returns a value converted to another type, such as {@code row.get("seats", Integer::valueOf)}.
     *
     * @throws DataFormatException if the value is missing or the converter rejects it
     */
    public <T> T get(String column, Function<String, T> converter) throws DataFormatException {
        String value = get(column);
        try {
            return converter.apply(value);
        } catch (IllegalArgumentException | DateTimeException e) {
            throw error("invalid value for " + column + ": " + value, e);
        }
    }

    /**
     * Creates an exception that points to this line.
     */
    DataFormatException error(String problem, Throwable cause) {
        return new DataFormatException(fileName, lineNumber, problem, cause);
    }
}
