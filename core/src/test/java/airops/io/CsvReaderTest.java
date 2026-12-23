package airops.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import airops.common.DataFormatException;

class CsvReaderTest {

    @TempDir
    private Path folder;

    @Test
    void readsValuesByColumnName() throws IOException, DataFormatException {
        List<CsvRow> rows = read("code, seats\nA320, 180\nATR72,120\n");

        assertEquals(2, rows.size());
        assertEquals("A320", rows.get(0).get("code"));
        assertEquals(Integer.valueOf(120), rows.get(1).get("seats", Integer::valueOf));
    }

    @Test
    void readsQuotedValues() throws IOException, DataFormatException {
        CsvRow row = read("name,city\n\"Airport, \"\"North\"\"\",Paris\n").get(0);

        assertEquals("Airport, \"North\"", row.get("name"));
        assertEquals("Paris", row.get("city"));
    }

    @Test
    void acceptsWindowsFilesWithByteOrderMarkAndBlankLines() throws IOException, DataFormatException {
        List<CsvRow> rows = read("\uFEFFcode\r\n\r\nOTP\r\n");

        assertEquals("OTP", rows.get(0).get("code"));
    }

    @Test
    void aFileWithOnlyAHeaderHasNoRows() throws IOException, DataFormatException {
        assertTrue(read("code\n").isEmpty());
    }

    @Test
    void refusesAnEmptyFile() {
        assertProblem("", 1, "the file is empty");
    }

    @Test
    void refusesALineWithTheWrongNumberOfValues() {
        assertProblem("code,seats\nA320,180\nATR72\n", 3, "expected 2 values, but found 1");
    }

    @Test
    void refusesAnUnclosedQuote() {
        assertProblem("name\n\"Otopeni\n", 2, "a quoted value is not closed");
    }

    @Test
    void reportsMissingColumnsAndValues() throws IOException, DataFormatException {
        CsvRow row = read("code,seats\nA320,\n").get(0);

        assertEquals("test.csv, line 2: there is no column named fuel",
                assertThrows(DataFormatException.class, () -> row.get("fuel")).getMessage());
        assertEquals("test.csv, line 2: the value of seats is missing",
                assertThrows(DataFormatException.class, () -> row.get("seats")).getMessage());
    }

    @Test
    void tellsWhetherAValueIsPresent() throws IOException, DataFormatException {
        CsvRow row = read("code,seats\nA320,\n").get(0);

        assertTrue(row.has("code"));
        assertFalse(row.has("seats"));
        assertThrows(DataFormatException.class, () -> row.has("fuel"));
    }

    @Test
    void reportsValuesThatCannotBeConverted() throws IOException, DataFormatException {
        CsvRow row = read("seats\nmany\n").get(0);

        DataFormatException e = assertThrows(DataFormatException.class, () -> row.get("seats", Integer::valueOf));

        assertEquals("test.csv, line 2: invalid value for seats: many", e.getMessage());
        assertEquals(NumberFormatException.class, e.getCause().getClass());
    }

    @Test
    void reportsAMissingFile() {
        assertThrows(NoSuchFileException.class, () -> new CsvReader().read(folder.resolve("missing.csv")));
    }

    private void assertProblem(String content, int expectedLine, String expectedProblem) {
        DataFormatException e = assertThrows(DataFormatException.class, () -> read(content));
        assertEquals(expectedLine, e.lineNumber());
        assertEquals("test.csv, line " + expectedLine + ": " + expectedProblem, e.getMessage());
    }

    private List<CsvRow> read(String content) throws IOException, DataFormatException {
        return new CsvReader().read(Files.writeString(folder.resolve("test.csv"), content));
    }
}
