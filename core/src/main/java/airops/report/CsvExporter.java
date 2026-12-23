package airops.report;

import java.io.IOException;
import java.util.List;

/**
 * Writes a report for spreadsheets and other programs. Each line holds one value, so that all tables fit in one file.
 */
public final class CsvExporter extends ReportExporter {

    @Override
    protected void writeStart(Appendable out) throws IOException {
        writeLine(List.of("table", "row", "column", "value"), out);
    }

    @Override
    protected void writeTable(ReportTable table, Appendable out) throws IOException {
        for (List<String> row : table.rows()) {
            for (int column = 1; column < row.size(); column++) {
                writeLine(List.of(table.title(), row.get(0), table.columns().get(column), row.get(column)), out);
            }
        }
    }

    private static void writeLine(List<String> values, Appendable out) throws IOException {
        String separator = "";
        for (String value : values) {
            out.append(separator).append(quoteIfNeeded(value));
            separator = ",";
        }
        out.append('\n');
    }

    private static String quoteIfNeeded(String value) {
        boolean special = value.contains(",") || value.contains("\"") || value.contains("\n");
        return special ? '"' + value.replace("\"", "\"\"") + '"' : value;
    }
}
