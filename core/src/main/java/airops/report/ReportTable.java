package airops.report;

import java.util.List;

/**
 * One part of a report, with values that are ready to be written.
 *
 * @param columns the names of the columns; the first one says what each row is about
 */
public record ReportTable(String title, List<String> columns, List<List<String>> rows) {

    public ReportTable {
        columns = List.copyOf(columns);
        rows = List.copyOf(rows);
        for (List<String> row : rows) {
            if (row.size() != columns.size()) {
                throw new IllegalArgumentException("Table '" + title + "' needs " + columns.size()
                        + " values in each row, but one has " + row.size());
            }
        }
    }
}
