package net.interplay.simplestoragemanager.logic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ManualInsertionRulesTest {
    @Test
    void rightClickRequestsExactlyOneItem() {
        assertEquals(1, ManualInsertionRules.clickRequest(64, true));
        assertEquals(0, ManualInsertionRules.clickRequest(0, true));
        assertEquals(64, ManualInsertionRules.clickRequest(64, false));
        assertEquals(0, ManualInsertionRules.clickRequest(-4, false));
    }

    @Test
    void leftDragEqualisesBetweenEligibleSlotsAndLeavesRemainder() {
        ManualInsertionRules.DragPlan plan =
                ManualInsertionRules.planDrag(10, List.of(3, 5, 0, 5), false);

        assertEquals(List.of(3, 3, 0, 3), plan.insertions());
        assertEquals(1, plan.remainingCount());
    }

    @Test
    void rightDragInsertsOnePerVisitedSlot() {
        ManualInsertionRules.DragPlan plan =
                ManualInsertionRules.planDrag(10, List.of(64, 64, 64), true);

        assertEquals(List.of(1, 1, 1), plan.insertions());
        assertEquals(7, plan.remainingCount());
    }

    @Test
    void noEligibleSlotsLeavesEverythingInCursor() {
        ManualInsertionRules.DragPlan plan = ManualInsertionRules.planDrag(10, List.of(0, 0), false);
        assertEquals(List.of(0, 0), plan.insertions());
        assertEquals(10, plan.remainingCount());
    }

    @Test
    void acceptedCountIsTheDifferenceBetweenOfferedAndRemainder() {
        assertEquals(6, ManualInsertionRules.acceptedCount(10, 4));
        assertEquals(0, ManualInsertionRules.acceptedCount(10, 10));
        assertEquals(0, ManualInsertionRules.acceptedCount(-1, 0));
    }

    @Test
    void remainingCapacityClampsNegativeValues() {
        assertEquals(5, ManualInsertionRules.remainingCapacity(64, 59));
        assertEquals(0, ManualInsertionRules.remainingCapacity(64, 64));
        assertEquals(0, ManualInsertionRules.remainingCapacity(64, 70));
    }

    @Test
    void lockedDragOnlyStartsInOriginOrPlayerInventory() {
        assertTrue(ManualInsertionRules.isOriginDragStartAllowed(false, true, false));
        assertTrue(ManualInsertionRules.isOriginDragStartAllowed(true, false, false));
        assertTrue(ManualInsertionRules.isOriginDragStartAllowed(true, true, true));
        assertFalse(ManualInsertionRules.isOriginDragStartAllowed(true, true, false));

        assertTrue(ManualInsertionRules.isManualDragStartAllowed(true, true, false, true));
        assertTrue(ManualInsertionRules.isManualDragStartAllowed(true, true, true, false));
        assertFalse(ManualInsertionRules.isManualDragStartAllowed(true, true, false, false));
        assertTrue(ManualInsertionRules.isManualDragStartAllowed(true, false, false, false));
    }
}
