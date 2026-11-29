package net.interplay.simplestoragemanager.logic;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BasicLogicRulesTest {
    @Test
    void basicRangeIsMeasuredFromBlockCenterAndUsesSquareDistance() {
        assertEquals(0.0,
                TerminalRange.distanceSquaredToBlockCenter(0.5, 0.5, 0.5, 0, 0, 0), 1e-9);
        assertEquals(TerminalRange.BASIC_RANGE * TerminalRange.BASIC_RANGE,
                TerminalRange.distanceSquaredToBlockCenter(500.5, 0.5, 0.5, 0, 0, 0), 1e-9);
        assertTrue(TerminalRange.isWithinBasicRange(500.5, 0.5, 0.5, 500, 0, 0));
        assertFalse(TerminalRange.isWithinBasicRange(1000.6, 0.5, 0.5, 500, 0, 0));
        assertFalse(TerminalRange.isWithinBasicRange(0.5, 0.5, 0.5, 501, 0, 0));
    }

    @Test
    void searchIsPartialAndCaseInsensitive() {
        assertTrue(StorageSearch.matches("Iron Chest", "chest"));
        assertTrue(StorageSearch.matches("Iron Chest", "IRON"));
        assertFalse(StorageSearch.matches("Iron Chest", "gold"));
        assertTrue(StorageSearch.matches("Iron Chest", null));
        assertTrue(StorageSearch.matches("Iron Chest", "  "));
        assertFalse(StorageSearch.matches(null, "chest"));
    }

    @Test
    void scaleTableUsesBigOnlyForOneAndTwo() {
        assertFalse(TerminalScaleChoice.useBig(0)); // Auto
        assertTrue(TerminalScaleChoice.useBig(1));
        assertTrue(TerminalScaleChoice.useBig(2));
        assertFalse(TerminalScaleChoice.useBig(3));
        assertFalse(TerminalScaleChoice.useBig(4));
    }

    @Test
    void ownershipRequiresNonNullOwnerForUse() {
        UUID owner = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        assertTrue(TerminalOwnershipRules.canConnectInventory(null, owner));
        assertFalse(TerminalOwnershipRules.canConnectInventory(other, owner));
        assertTrue(TerminalOwnershipRules.canConnectInventory(owner, owner));

        assertFalse(TerminalOwnershipRules.canUseConnectedInventories(null, owner));
        assertTrue(TerminalOwnershipRules.canUseConnectedInventories(owner, owner));
        assertFalse(TerminalOwnershipRules.canUseConnectedInventories(other, owner));
    }

    @Test
    void multiblockNeverExceedsFiveByFiveByFive() {
        assertTrue(MultiblockBounds.fits(0, 0, 0, 0, 0, 0, 4, 4, 4));
        assertFalse(MultiblockBounds.fits(0, 0, 0, 0, 0, 0, 5, 0, 0));
        assertFalse(MultiblockBounds.fits(0, 0, 0, 0, 0, 0, 0, 5, 0));
        assertFalse(MultiblockBounds.fits(0, 0, 0, 0, 0, 0, 0, 0, 5));
        assertTrue(MultiblockBounds.fits(-2, -2, -2, 2, 2, 2, 2, 2, 2));
    }

    @Test
    void titleScrollRangeNeverNegative() {
        assertEquals(0, TerminalTitleLogic.scrollRange(50, 100));
        assertEquals(50, TerminalTitleLogic.scrollRange(150, 100));
        assertEquals(40L, TerminalTitleLogic.directionTicks());
        assertEquals(60L, TerminalTitleLogic.pauseTicks());
    }

    @Test
    void titleOffsetCyclesLeftHoldRightHold() {
        long d = TerminalTitleLogic.directionTicks();
        long p = TerminalTitleLogic.pauseTicks();
        assertEquals(0.0, TerminalTitleLogic.scrollOffset(0, 0, d, p, 100));
        assertEquals(-100.0, TerminalTitleLogic.scrollOffset(d, 0, d, p, 100));
        assertEquals(-100.0, TerminalTitleLogic.scrollOffset(d + p - 1, 0, d, p, 100));
        assertEquals(0.0, TerminalTitleLogic.scrollOffset(d + p + d, 0, d, p, 100));
        assertEquals(0.0, TerminalTitleLogic.scrollOffset(0, 0, d, p, 0));
    }
}
