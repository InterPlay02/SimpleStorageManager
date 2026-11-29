package net.interplay.simplestoragemanager.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InsertionAndCapacityRulesTest {
    @Test
    void extractionUsesItemLimitAndRightClickRoundsUp() {
        assertEquals(64, TerminalInsertionRules.extractionCount(64, 64, false));
        assertEquals(16, TerminalInsertionRules.extractionCount(64, 16, false));
        assertEquals(0, TerminalInsertionRules.extractionCount(64, 0, false));
        assertEquals(32, TerminalInsertionRules.extractionCount(64, 64, true));
        assertEquals(8, TerminalInsertionRules.extractionCount(64, 16, true));
        assertEquals(1, TerminalInsertionRules.extractionCount(1, 1, true));
        assertEquals(1, TerminalInsertionRules.extractionCount(64, 1, true));
        assertEquals(5, ManualExtractionRules.rightClickAmount(9, 64));
        assertEquals(1, ManualExtractionRules.rightClickAmount(1, 64));
        assertEquals(0, ManualExtractionRules.rightClickAmount(0, 64));
    }

    @Test
    void shiftExtractionNeverExceedsAvailableOrItemLimit() {
        assertEquals(16, TerminalInsertionRules.shiftExtractionCount(64, 16));
        assertEquals(5, TerminalInsertionRules.shiftExtractionCount(5, 64));
        assertEquals(0, TerminalInsertionRules.shiftExtractionCount(5, 0));
    }

    @Test
    void insertionPassesPutPartialStacksBeforeEmptySlots() {
        assertTrue(TerminalInsertionRules.acceptsSlot(false, true, 0));
        assertFalse(TerminalInsertionRules.acceptsSlot(true, true, 0));
        assertFalse(TerminalInsertionRules.acceptsSlot(false, false, 0));
        assertTrue(TerminalInsertionRules.acceptsSlot(true, false, 1));
        assertFalse(TerminalInsertionRules.acceptsSlot(false, true, 1));
        assertEquals(2, TerminalInsertionRules.PASS_COUNT);
    }

    @Test
    void previewCapacityRespectsItemLimitExceptForOversizedSlots() {
        assertEquals(0, TerminalInsertionRules.previewCapacity(64, 64));
        assertEquals(0, TerminalInsertionRules.previewCapacity(16, 64, 16));
        assertEquals(48, TerminalInsertionRules.previewCapacity(16, 64, 64));
        assertEquals(936, TerminalInsertionRules.previewCapacity(64, 1000, 64)); // slot limit wins above 64
        assertEquals(0, TerminalInsertionRules.previewCapacity(0, -1));
        assertEquals(0, TerminalInsertionRules.previewCapacity(100, 64));
    }

    @Test
    void creativeCopyUsesMinimumOfItemAndSlotLimit() {
        assertEquals(16, TerminalInsertionRules.creativeCopyLimit(16, 64));
        assertEquals(64, TerminalInsertionRules.creativeCopyLimit(64, 1000));
        assertEquals(0, TerminalInsertionRules.creativeCopyLimit(64, 0));
    }

    @Test
    void confirmedTransferUsesSimulatedValues() {
        assertEquals(5, TerminalInsertionRules.confirmedTransferCount(10, 5, 8));
        assertEquals(0, TerminalInsertionRules.confirmedTransferCount(10, 0, 8));
        assertEquals(0, TerminalInsertionRules.confirmedTransferCount(-2, 8, 8));
    }

    @Test
    void vanillaAndModdedSlotLimitsFollowTheOriginalFormula() {
        assertEquals(16, ShiftDragInsertionRules.vanillaTotalLimit(64, 16));
        assertEquals(64, ShiftDragInsertionRules.vanillaTotalLimit(64, 64));
        assertEquals(1000, ShiftDragInsertionRules.moddedTotalLimit(1000, 64));
        assertEquals(1000, ShiftDragInsertionRules.moddedTotalLimit(1000, 16));
        assertEquals(16, ShiftDragInsertionRules.moddedTotalLimit(64, 16));
        assertEquals(0, ShiftDragInsertionRules.effectiveCapacity(50, false));
        assertEquals(50, ShiftDragInsertionRules.effectiveCapacity(50, true));
    }
}
