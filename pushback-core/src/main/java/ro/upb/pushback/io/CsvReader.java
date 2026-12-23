package ro.upb.pushback.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ro.upb.pushback.common.DataFormatException;

/**
 * Reads comma-separated files whose first line names the columns.
 * <p>
 * A value may be quoted to contain commas, and a doubled quote inside it stands for one quote.
 * Blank lines are skipped. A value cannot span several lines.
 */
public final class CsvReader {

    private static final char SEPARATOR = ',';
    private static final char QUOTE = '"';
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    /**
     * @throws IOException         if the file cannot be read
     * @throws DataFormatException if the file is empty, or a line does not match the header
     */
    public List<CsvRow> read(Path file) throws IOException, DataFormatException {
        String fileName = file.getFileName().toString();
        List<CsvRow> rows = new ArrayList<>();
        List<String> header = null;
        int lineNumber = 0;

        for (String line : Files.readAllLines(file)) {
            lineNumber++;
            String content = lineNumber == 1 && line.startsWith(BYTE_ORDER_MARK) ? line.substring(1) : line;
            if (content.isBlank()) {
                continue;
            }
            List<String> values = split(content, fileName, lineNumber);
            if (header == null) {
                header = values;
            } else {
                rows.add(new CsvRow(fileName, lineNumber, toMap(header, values, fileName, lineNumber)));
            }
        }
        if (header == null) {
            throw new DataFormatException(fileName, 1, "the file is empty");
        }
        return rows;
    }

    private static Map<String, String> toMap(List<String> header, List<String> values, String fileName, int lineNumber)
            throws DataFormatException {
        if (values.size() != header.size()) {
            throw new DataFormatException(fileName, lineNumber,
                    "expected " + header.size() + " values, but found " + values.size());
        }
        Map<String, String> valuesByColumn = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            valuesByColumn.put(header.get(i), values.get(i));
        }
        return valuesByColumn;
    }

    private static List<String> split(String line, String fileName, int lineNumber) throws DataFormatException {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;

        for (int i = 0; i < line.length(); i++) {
            char character = line.charAt(i);
            if (character == QUOTE) {
                boolean escapedQuote = quoted && i + 1 < line.length() && line.charAt(i + 1) == QUOTE;
                if (escapedQuote) {
                    value.append(QUOTE);
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (character == SEPARATOR && !quoted) {
                values.add(value.toString().strip());
                value.setLength(0);
            } else {
                value.append(character);
            }
        }
        if (quoted) {
            throw new DataFormatException(fileName, lineNumber, "a quoted value is not closed");
        }
        values.add(value.toString().strip());
        return values;
    }
}
