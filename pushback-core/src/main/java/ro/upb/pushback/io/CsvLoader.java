package ro.upb.pushback.io;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import ro.upb.pushback.common.DataFormatException;
import ro.upb.pushback.common.EntityNotFoundException;

/**
 * Loads one entity from each line of a CSV file. Subclasses only say how a line becomes an entity;
 * every problem is reported with the file name and the line number.
 *
 * @param <T> the type of the entities
 */
public abstract class CsvLoader<T> {

    private final CsvReader reader = new CsvReader();

    /**
     * @throws IOException         if the file cannot be read
     * @throws DataFormatException if a line is malformed or describes an invalid entity
     */
    public final List<T> load(Path file) throws IOException, DataFormatException {
        List<T> entities = new ArrayList<>();
        for (CsvRow row : reader.read(file)) {
            try {
                entities.add(parse(row));
            } catch (IllegalArgumentException | EntityNotFoundException e) {
                throw row.error(e.getMessage(), e);
            }
        }
        return entities;
    }

    /**
     * @throws IllegalArgumentException if the values do not form a valid entity
     * @throws EntityNotFoundException  if the line refers to an entity that does not exist
     */
    protected abstract T parse(CsvRow row) throws DataFormatException, EntityNotFoundException;
}
