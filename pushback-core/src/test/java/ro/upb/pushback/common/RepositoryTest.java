package ro.upb.pushback.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class RepositoryTest {

    private record Gate(String id, int floor) implements Identifiable<String> {
    }

    private static final Gate B2 = new Gate("B2", 1);
    private static final Gate A1 = new Gate("A1", 0);

    private final Repository<String, Gate> gates = new Repository<>("gate");

    @Test
    void findsStoredEntities() throws OperationsException {
        gates.add(A1);

        assertEquals(Optional.of(A1), gates.find("A1"));
        assertEquals(A1, gates.require("A1"));
        assertTrue(gates.find("C3").isEmpty());
    }

    @Test
    void keepsTheOrderOfAddition() throws OperationsException {
        gates.addAll(List.of(B2, A1));

        assertEquals(List.of(B2, A1), List.copyOf(gates.all()));
        assertEquals(2, gates.size());
    }

    @Test
    void refusesADuplicateAndKeepsTheFirst() throws OperationsException {
        gates.add(A1);
        Gate sameId = new Gate("A1", 7);

        DuplicateEntityException e = assertThrows(DuplicateEntityException.class, () -> gates.add(sameId));

        assertEquals("Duplicate gate: A1", e.getMessage());
        assertEquals(A1, gates.require("A1"));
    }

    @Test
    void requireNamesTheMissingEntity() {
        EntityNotFoundException e = assertThrows(EntityNotFoundException.class, () -> gates.require("C3"));

        assertEquals("Unknown gate: C3", e.getMessage());
    }

    @Test
    void allIsReadOnly() {
        assertThrows(UnsupportedOperationException.class, () -> gates.all().add(A1));
    }
}
