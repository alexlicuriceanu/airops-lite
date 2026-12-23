package airops.crew;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static airops.fixtures.Fixtures.A320;
import static airops.fixtures.Fixtures.ATR72;
import static airops.fixtures.Fixtures.cabinCrew;
import static airops.fixtures.Fixtures.captain;
import static airops.fixtures.Fixtures.firstOfficer;

import org.junit.jupiter.api.Test;

class CrewMemberTest {

    private final CrewMember captain = captain("C1", "A320");
    private final CrewMember firstOfficer = firstOfficer("F1", "A320");
    private final CrewMember cabinCrew = cabinCrew("K1");

    @Test
    void onlyPilotsNeedATypeRating() {
        assertTrue(captain.isQualifiedFor(A320));
        assertFalse(captain.isQualifiedFor(ATR72));
        assertFalse(firstOfficer.isQualifiedFor(ATR72));
        assertTrue(cabinCrew.isQualifiedFor(ATR72));
    }

    @Test
    void aCaptainCanReplaceAFirstOfficerButNotTheOtherWayAround() {
        assertTrue(captain.canReplace(captain("C2")));
        assertTrue(captain.canReplace(firstOfficer));
        assertFalse(captain.canReplace(cabinCrew));
        assertTrue(firstOfficer.canReplace(firstOfficer("F2")));
        assertFalse(firstOfficer.canReplace(captain));
        assertTrue(cabinCrew.canReplace(cabinCrew("K2")));
        assertFalse(cabinCrew.canReplace(firstOfficer));
    }

    @Test
    void crewMembersAreEqualIfTheirIdsAre() {
        assertEquals(captain, captain("C1"));
        assertEquals(captain.hashCode(), captain("C1").hashCode());
        assertNotEquals(captain, firstOfficer);
        assertNotEquals(captain, null);
        assertEquals("First officer Name F1 (F1)", firstOfficer.toString());
    }
}
