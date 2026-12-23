package ro.upb.pushback.fleet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AircraftFactoryTest {

    private final AircraftFactory factory = new AircraftFactory();

    @ParameterizedTest
    @CsvSource({
        "ATR72, Turboprop, 30",
        "A320, NarrowBody,  40",
        "B737, NarrowBody,  40",
        "A330, WideBody,    90",
        "B787, WideBody,    90"
    })
    void createsTheRightKindOfAircraft(String typeCode, String expectedClass, long expectedTurnaroundMinutes) {
        Aircraft aircraft = factory.create(typeCode, "YR-TST");

        assertEquals(expectedClass, aircraft.getClass().getSimpleName());
        assertEquals(expectedTurnaroundMinutes, aircraft.minimumTurnaround().toMinutes());
        assertEquals("YR-TST", aircraft.tailNumber());
        assertEquals("YR-TST (" + typeCode + ")", aircraft.toString());
    }

    @Test
    void offersEveryTemplate() {
        assertEquals(Set.of("ATR72", "A320", "B737", "A330", "B787"), factory.typeCodes());
    }

    @Test
    void refusesAnUnknownType() {
        IllegalArgumentException e =
                assertThrows(IllegalArgumentException.class, () -> factory.create("C919", "YR-TST"));

        assertTrue(e.getMessage().contains("C919"));
    }

    @Test
    void copiesShareTheConfigurationButNotTheIdentity() {
        Aircraft original = factory.create("A320", "YR-ONE");
        Aircraft copy = original.copyAs("YR-TWO");

        assertInstanceOf(NarrowBody.class, copy);
        assertSame(original.spec(), copy.spec());
        assertNotEquals(original, copy);
    }

    @Test
    void aircraftAreEqualByTailNumber() {
        Aircraft first = factory.create("A320", "YR-ONE");
        Aircraft second = factory.create("A320", "YR-ONE");

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @ParameterizedTest
    @CsvSource({"0, 1, 1", "1, 0, 1", "1, 1, -5"})
    void specRefusesFiguresThatAreNotPositive(int seats, int cost, int fuel) {
        assertThrows(IllegalArgumentException.class, () -> new AircraftSpec("A320", seats, cost, fuel));
    }
}
