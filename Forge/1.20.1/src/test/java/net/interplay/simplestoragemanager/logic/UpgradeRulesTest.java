package net.interplay.simplestoragemanager.logic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UpgradeRulesTest {
    @Test
    void slotPositionsMatchOriginalContract() {
        assertEquals(0, UpgradeSlotRules.TOP_SLOT);
        assertEquals(1, UpgradeSlotRules.MIDDLE_SLOT);
        assertEquals(2, UpgradeSlotRules.BOTTOM_SLOT);
    }

    @Test
    void placementRequiresLowerUpgradeChain() {
        assertFalse(UpgradeSlotRules.canPlace(UpgradeSlotRules.TOP_SLOT, UpgradeSlotRules.LEVEL_3, false, false));
        assertFalse(UpgradeSlotRules.canPlace(UpgradeSlotRules.TOP_SLOT, UpgradeSlotRules.LEVEL_3, true, false));
        assertTrue(UpgradeSlotRules.canPlace(UpgradeSlotRules.TOP_SLOT, UpgradeSlotRules.LEVEL_3, true, true));

        assertFalse(UpgradeSlotRules.canPlace(UpgradeSlotRules.MIDDLE_SLOT, UpgradeSlotRules.LEVEL_2, false, false));
        assertTrue(UpgradeSlotRules.canPlace(UpgradeSlotRules.MIDDLE_SLOT, UpgradeSlotRules.LEVEL_2, true, false));

        assertTrue(UpgradeSlotRules.canPlace(UpgradeSlotRules.BOTTOM_SLOT, UpgradeSlotRules.LEVEL_1, false, false));
        assertFalse(UpgradeSlotRules.canPlace(UpgradeSlotRules.BOTTOM_SLOT, UpgradeSlotRules.LEVEL_2, true, false));
        assertFalse(UpgradeSlotRules.canPlace(UpgradeSlotRules.TOP_SLOT, UpgradeSlotRules.LEVEL_1, true, true));
    }

    @Test
    void removalIsBlockedByHigherInstalledUpgrade() {
        assertTrue(UpgradeSlotRules.canRemove(UpgradeSlotRules.TOP_SLOT, true, true));
        assertFalse(UpgradeSlotRules.canRemove(UpgradeSlotRules.MIDDLE_SLOT, false, true));
        assertTrue(UpgradeSlotRules.canRemove(UpgradeSlotRules.MIDDLE_SLOT, false, false));
        assertFalse(UpgradeSlotRules.canRemove(UpgradeSlotRules.BOTTOM_SLOT, true, false));
        assertFalse(UpgradeSlotRules.canRemove(UpgradeSlotRules.BOTTOM_SLOT, false, true));
        assertTrue(UpgradeSlotRules.canRemove(UpgradeSlotRules.BOTTOM_SLOT, false, false));
    }

    @Test
    void emptyLevel2DoesNotCountAsEffectiveLevel() {
        assertEquals(0, UpgradeAccessRules.effectiveLevel(false, false, false, false));
        assertEquals(UpgradeSlotRules.LEVEL_1,
                UpgradeAccessRules.effectiveLevel(true, true, false, false));
        assertEquals(UpgradeSlotRules.LEVEL_2,
                UpgradeAccessRules.effectiveLevel(true, true, true, false));
        assertEquals(UpgradeSlotRules.LEVEL_3,
                UpgradeAccessRules.effectiveLevel(true, true, true, true));
        assertEquals(UpgradeSlotRules.LEVEL_3,
                UpgradeAccessRules.effectiveLevel(false, false, false, true));
    }

    @Test
    void distanceLimitOnlyAppliesToBasicTerminal() {
        assertTrue(UpgradeAccessRules.allowsDistanceLimit(0));
        assertFalse(UpgradeAccessRules.allowsDistanceLimit(UpgradeSlotRules.LEVEL_1));
        assertFalse(UpgradeAccessRules.allowsDistanceLimit(UpgradeSlotRules.LEVEL_2));
        assertFalse(UpgradeAccessRules.allowsDistanceLimit(UpgradeSlotRules.LEVEL_3));

        // 600 blocks away: allowed with any upgrade, denied without.
        assertFalse(UpgradeAccessRules.isWithinRange(0, 0, 0, 0, 600, 0, 0));
        assertTrue(UpgradeAccessRules.isWithinRange(UpgradeSlotRules.LEVEL_1, 0, 0, 0, 600, 0, 0));
    }

    @Test
    void dimensionRulesPerLevel() {
        Set<String> selected = Set.of("minecraft:the_nether");
        assertTrue(UpgradeAccessRules.allowsDimension(0, "minecraft:overworld", "minecraft:overworld", selected));
        assertFalse(UpgradeAccessRules.allowsDimension(0, "minecraft:overworld", "minecraft:the_nether", selected));
        assertTrue(UpgradeAccessRules.allowsDimension(UpgradeSlotRules.LEVEL_1,
                "minecraft:overworld", "minecraft:overworld", selected));
        assertTrue(UpgradeAccessRules.allowsDimension(UpgradeSlotRules.LEVEL_2,
                "minecraft:overworld", "minecraft:the_nether", selected));
        assertFalse(UpgradeAccessRules.allowsDimension(UpgradeSlotRules.LEVEL_2,
                "minecraft:overworld", "minecraft:end", selected));
        assertTrue(UpgradeAccessRules.allowsDimension(UpgradeSlotRules.LEVEL_3,
                "minecraft:overworld", "minecraft:end", selected));
    }

    @Test
    void selectionValidationRejectsDuplicatesUnknownAndMoreThanFive() {
        Set<String> registered = Set.of("a", "b", "c", "d", "e", "f");
        assertTrue(UpgradeAccessRules.isValidSelection(List.of("a", "b", "c"), registered));
        assertTrue(UpgradeAccessRules.isValidSelection(List.of(), registered));
        assertFalse(UpgradeAccessRules.isValidSelection(List.of("a", "a"), registered));
        assertFalse(UpgradeAccessRules.isValidSelection(List.of("a", "unknown"), registered));
        assertFalse(UpgradeAccessRules.isValidSelection(List.of("a", "b", "c", "d", "e", "f"), registered));
    }
}
