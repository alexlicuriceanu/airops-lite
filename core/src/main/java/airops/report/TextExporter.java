package airops.report;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes a report for people, with columns that line up.
 */
public final class TextExporter extends ReportExporter {

    private static final String GAP = "  ";

    @Override
    protected void writeTable(ReportTable table, Appendable out) throws IOException {
        List<Integer> widths = widthsOf(table);
        out.append(table.title()).append(System.lineSeparator());
        writeRow(table.columns(), widths, out);
        for (List<String> row : table.rows()) {
            writeRow(row, widths, out);
        }
        out.append(System.lineSeparator());
    }

    private static List<Integer> widthsOf(ReportTable table) {
        List<Integer> widths = new ArrayList<>();
        for (int column = 0; column < table.columns().size(); column++) {
            int width = table.columns().get(column).length();
            for (List<String> row : table.rows()) {
                width = Math.max(width, row.get(column).length());
            }
            widths.add(width);
        }
        return widths;
    }

    /**
     * The first column is aligned to the left, and the numbers in the others to the right.
     */
    private static void writeRow(List<String> row, List<Integer> widths, Appendable out) throws IOException {
        StringBuilder line = new StringBuilder(GAP).append(row.get(0));
        line.repeat(' ', widths.get(0) - row.get(0).length());
        for (int column = 1; column < row.size(); column++) {
            line.append(GAP).repeat(' ', widths.get(column) - row.get(column).length()).append(row.get(column));
        }
        out.append(line).append(System.lineSeparator());
    }
}
