package net.interplay.simplestoragemanager.integration;

import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

final class SophisticatedInventoryManualClicks {
    private SophisticatedInventoryManualClicks() {
    }

    static int insert(IItemHandler exposed, InventoryHandler inventory, int slot,
                      ItemStack carried, int requested) {
        if (!isValidTarget(exposed, inventory, slot, carried) || requested <= 0) return 0;

        ItemStack before = inventory.getStackInSlot(slot).copy();
        if (!ItemStack.matches(exposed.getStackInSlot(slot), before)
                || !before.isEmpty() && !ItemStack.isSameItemSameComponents(before, carried)) return 0;

        int offeredCount = Math.min(requested, carried.getCount());
        ItemStack offered = carried.copyWithCount(offeredCount);
        int simulatedAccepted = simulatedAccepted(inventory, slot, offered);
        if (simulatedAccepted <= 0) return 0;

        // Sophisticated Core 1.21.11 removed the `simulate` flag from insertItemOnlyToSlot; it is
        // now a real, committing insert. Simulate through the transactional ResourceHandler API
        // first, then commit only the accepted amount through insertItemOnlyToSlot so upgrades
        // and slot tracking still run on the real insertion.
        ItemStack executionOffer = carried.copyWithCount(simulatedAccepted);
        ItemStack executionRemainder = inventory.insertItemOnlyToSlot(slot, executionOffer);
        int inserted = isValidRemainder(carried, simulatedAccepted, executionRemainder)
                ? ManualInsertionRules.acceptedCount(simulatedAccepted, executionRemainder.getCount())
                : observedInsertionCount(inventory.getStackInSlot(slot), before, carried, simulatedAccepted);
        carried.shrink(inserted);
        return inserted;
    }

    static int simulatedCapacity(IItemHandler exposed, InventoryHandler inventory, int slot, ItemStack carried) {
        if (!isValidTarget(exposed, inventory, slot, carried)) return 0;

        ItemStack before = inventory.getStackInSlot(slot).copy();
        if (!ItemStack.matches(exposed.getStackInSlot(slot), before)
                || !before.isEmpty() && !ItemStack.isSameItemSameComponents(before, carried)) return 0;

        return simulatedAccepted(inventory, slot, carried);
    }

    static boolean restore(IItemHandler exposed, InventoryHandler inventory, int slot, ItemStack stack) {
        if (slot < 0 || slot >= inventory.size() || stack.isEmpty()) return false;
        inventory.setStackInSlot(slot, stack.copy());
        return ItemStack.matches(inventory.getStackInSlot(slot), stack);
    }

    /** True when the legacy exposed handler is backed by this external ResourceHandler. */
    static boolean matchesExternal(IItemHandler exposed, ResourceHandler<ItemResource> external) {
        if (exposed == null || external == null || external.size() != exposed.getSlots()) return false;
        for (int slot = 0; slot < external.size(); slot++) {
            if (!ItemStack.matches(exposed.getStackInSlot(slot), external.getResource(slot)
                    .toStack(external.getAmountAsInt(slot)))) return false;
        }
        return true;
    }

    private static int simulatedAccepted(InventoryHandler inventory, int slot, ItemStack offered) {
        if (offered.isEmpty()) return 0;
        ItemResource resource = ItemResource.of(offered);
        try (Transaction transaction = Transaction.openRoot()) {
            int accepted = inventory.insert(slot, resource, offered.getCount(), transaction);
            // Closing without commit rolls the transaction back: no items are actually moved.
            return Math.max(0, Math.min(offered.getCount(), accepted));
        }
    }

    private static boolean isValidTarget(IItemHandler exposed, InventoryHandler inventory,
                                         int slot, ItemStack stack) {
        return exposed != null && inventory != null && !stack.isEmpty()
                && slot >= 0 && slot < inventory.size() && slot < exposed.getSlots()
                && exposed.isItemValid(slot, stack);
    }

    private static boolean isValidRemainder(ItemStack original, int offeredCount, ItemStack remainder) {
        return remainder.isEmpty()
                || ItemStack.isSameItemSameComponents(original, remainder)
                && remainder.getCount() >= 0 && remainder.getCount() <= offeredCount;
    }

    private static int observedInsertionCount(ItemStack after, ItemStack before, ItemStack inserted, int limit) {
        if (after.isEmpty() || !ItemStack.isSameItemSameComponents(after, inserted)) return 0;
        int beforeCount = before.isEmpty() ? 0 : before.getCount();
        return Math.min(limit, Math.max(0, after.getCount() - beforeCount));
    }
}
