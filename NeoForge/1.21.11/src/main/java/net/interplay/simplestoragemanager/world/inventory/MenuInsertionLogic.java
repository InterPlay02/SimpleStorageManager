package net.interplay.simplestoragemanager.world.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.world.TerminalOriginMemory;
import net.interplay.simplestoragemanager.world.TerminalSavedData;
import static net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu.*;

/** Shared item-insertion and extraction rules for remote and player inventory handlers. */
final class MenuInsertionLogic {
    private MenuInsertionLogic() { }

    // Locked returns merge into matching origin stacks before using empty slots.
    static int insertIntoRememberedOrigins(StorageManagerGUIMenu menu, ItemStack stack, int maximum) {
        final Player entity = menu.entity;
        if (!(entity instanceof ServerPlayer player) || stack.isEmpty() || maximum <= 0
                || !menu.inventoryLockEnabled(player)) return 0;
        UUID id = menu.terminalId();
        if (id == null) return 0;
        List<TerminalConnection> currentConnections = TerminalSavedData.get(player.level()).connections(id);
        int inserted = 0;
        List<TerminalConnection> visited = new ArrayList<>();
        for (TerminalOriginMemory.OriginRecord record : TerminalOriginMemory.records(player, id)) {
            if (stack.isEmpty() || inserted >= maximum) break;
            if (!ItemStack.isSameItemSameComponents(record.item(), stack)) continue;
            if (visited.stream().anyMatch(connection -> menu.sameOriginConnection(connection, record.connection()))) {
                continue;
            }
            visited.add(record.connection());
            List<TerminalOriginMemory.OriginRecord> originRecords = TerminalOriginMemory.records(player, id).stream()
                    .filter(candidate -> ItemStack.isSameItemSameComponents(candidate.item(), stack)
                            && menu.sameOriginConnection(candidate.connection(), record.connection()))
                    .toList();
            TerminalConnection current = currentConnections.stream()
                    .filter(connection -> menu.sameOriginConnection(connection, record.connection()))
                    .findFirst().orElse(null);
            if (current == null) {
                MenuTransferLogic.discardOriginRecords(menu, player, id, originRecords);
                continue;
            }
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, current, true);
            if (resolution.status() != ConnectionStatus.AVAILABLE || resolution.adapter() == null) {
                MenuTransferLogic.discardOriginRecords(menu, player, id, originRecords);
                continue;
            }
            int pending = originRecords.stream().mapToInt(TerminalOriginMemory.OriginRecord::remaining).sum();
            int requested = Math.min(Math.min(stack.getCount(), maximum - inserted), pending);
            if (requested <= 0) continue;
            int moved = insertIntoOriginInventory(menu, resolution.adapter().handler(), stack, requested, current);
            if (moved > 0) {
                stack.shrink(moved);
                inserted += moved;
                MenuTransferLogic.consumeOriginRecords(menu, player, id, originRecords, moved);
            }
        }
        return inserted;
    }

    private static int insertIntoOriginInventory(StorageManagerGUIMenu menu, IItemHandler handler, ItemStack stack,
                                                 int requested, TerminalConnection connection) {
        if (stack.isEmpty() || requested <= 0) return 0;
        return insertIntoDestinations(menu, stack, requested, destinationsFor(menu, handler, 0, handler.getSlots(), connection));
    }

    static List<RemoteDestination> displayedDestinations(StorageManagerGUIMenu menu) {
        List<ServerSection> serverSections = menu.serverSections;
        List<RemoteDestination> destinations = new ArrayList<>();
        for (ServerSection section : serverSections) {
            if (!section.searchResults().isEmpty()) {
                for (SearchEntry entry : section.searchResults()) {
                    menu.addDisplayedDestination(destinations, entry.connection(), entry.slot());
                }
                continue;
            }
            if (section.connection() == null) continue;
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, section.connection(), true);
            InventoryAdapter adapter = resolution.adapter();
            if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null) continue;
            for (int slot = 0; slot < Math.min(section.slotCount(), adapter.getSlots()); slot++) {
                destinations.add(new RemoteDestination(adapter.handler(), slot, section.connection()));
            }
        }
        return destinations;
    }

    static boolean canAcceptRemoteSlot(StorageManagerGUIMenu menu, IItemHandler handler, int slot, ItemStack stack) {
        ItemStack existing = handler.getStackInSlot(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) return false;
        if (!handler.isItemValid(slot, stack)) return false;
        ItemStack simulatedRemainder = handler.insertItem(slot, stack.copyWithCount(1), true);
        return isValidRemainder(menu, stack, 1, simulatedRemainder)
                && simulatedRemainder.getCount() == 0;
    }

    static boolean filterAllowsInsertion(StorageManagerGUIMenu menu, TerminalConnection connection, ItemStack stack) {
        final Level world = menu.world;
        if (stack.isEmpty() || connection == null) return true;
        InventoryFilterLogic.FilterConfig config = TerminalSavedData.get((ServerLevel) world)
                .getFilterConfig(connection.connectionId());
        return InventoryFilterLogic.isInsertAllowed(config, stack);
    }

    static boolean moveRemoteToPlayer(StorageManagerGUIMenu menu, ServerPlayer player, InventoryAdapter adapter, int slot) {
        IItemHandler sourceHandler = adapter.handler();
        ItemStack source = sourceHandler.getStackInSlot(slot).copy();
        if (source.isEmpty()) return false;
        int requested = TerminalInsertionRules.shiftExtractionCount(
                source.getCount(), source.getMaxStackSize());
        ItemStack simulatedExtraction = sourceHandler.extractItem(slot, requested, true);
        if (!ItemStack.isSameItemSameComponents(source, simulatedExtraction) || simulatedExtraction.isEmpty()) {
            return false;
        }

        int playerCapacity = simulatePlayerInsertion(menu, simulatedExtraction,
                Math.min(requested, simulatedExtraction.getCount()));
        int amount = TerminalInsertionRules.confirmedTransferCount(
                requested, simulatedExtraction.getCount(), playerCapacity);
        if (amount <= 0) return false;

        ItemStack extracted = extractRemoteSlot(menu, sourceHandler, slot, amount, adapter.connection());
        if (!ItemStack.isSameItemSameComponents(source, extracted) || extracted.isEmpty()) {
            return false;
        }
        int extractedCount = extracted.getCount();
        ItemStack offered = extracted.copy();
        MenuCraftingLogic.insertIntoPlayerInventory(menu, offered);
        int inserted = extractedCount - offered.getCount();
        if (inserted > 0) {
            menu.recordExtraction(player, adapter.connection(), slot, extracted.copyWithCount(inserted));
        }
        if (!offered.isEmpty()) returnToRemoteSlot(menu, sourceHandler, slot, offered, adapter.connection());
        return inserted > 0;
    }

    static int simulatePlayerInsertion(StorageManagerGUIMenu menu, ItemStack stack, int requested) {
        final int hotbarStart = menu.hotbarStart;
        final int mainInventoryStart = menu.mainInventoryStart;
        int inserted = simulateIntoPlayerRange(menu, stack, requested, mainInventoryStart, hotbarStart);
        return inserted + simulateIntoPlayerRange(menu, stack, requested - inserted, hotbarStart, hotbarStart + 9);
    }

    static int simulateIntoPlayerRange(StorageManagerGUIMenu menu, ItemStack stack, int requested, int start, int end) {
        if (stack.isEmpty() || requested <= 0) return 0;
        // Player inventory ranges are not remote connections, so no filter applies.
        List<RemoteDestination> destinations = destinationsFor(menu, MenuCraftingLogic.playerRangeHandler(menu, start, end, stack), 0, end - start, null);
        return simulateIntoDestinations(menu, stack, requested, destinations);
    }

    static List<RemoteDestination> destinationsFor(StorageManagerGUIMenu menu, IItemHandler handler, int start, int end,
                                                   TerminalConnection connection) {
        List<RemoteDestination> destinations = new ArrayList<>();
        for (int slot = Math.max(0, start); slot < Math.min(handler.getSlots(), end); slot++) {
            destinations.add(new RemoteDestination(handler, slot, connection));
        }
        return destinations;
    }

    static int insertIntoDestinations(StorageManagerGUIMenu menu, ItemStack stack, int requested, List<RemoteDestination> destinations) {
        return insertIntoDestinations(menu, stack, requested, destinations, false);
    }

    static int insertIntoDestinations(StorageManagerGUIMenu menu, ItemStack stack, int requested,
                                      List<RemoteDestination> destinations, boolean emptySlotsOnly) {
        if (stack.isEmpty() || requested <= 0) return 0;
        int inserted = 0;
        int firstPass = emptySlotsOnly ? 1 : 0;
        for (int pass = firstPass; pass < TerminalInsertionRules.PASS_COUNT && inserted < requested; pass++) {
            for (RemoteDestination destination : destinations) {
                if (inserted >= requested || stack.isEmpty()) break;
                IItemHandler handler = destination.handler();
                int slot = destination.slot();
                ItemStack existing = handler.getStackInSlot(slot);
                if (!acceptsInsertionSlot(menu, existing, stack, pass) || !handler.isItemValid(slot, stack)) continue;
                if (!filterAllowsInsertion(menu, destination.connection(), stack)) continue;
                inserted += insertRemoteSlot(menu, handler, slot, stack, requested - inserted,
                        destination.connection());
            }
        }
        return inserted;
    }

    static int simulateIntoDestinations(StorageManagerGUIMenu menu, ItemStack stack, int requested, List<RemoteDestination> destinations) {
        if (stack.isEmpty() || requested <= 0) return 0;
        int remaining = Math.min(requested, stack.getCount());
        for (int pass = 0; pass < TerminalInsertionRules.PASS_COUNT && remaining > 0; pass++) {
            for (RemoteDestination destination : destinations) {
                if (remaining <= 0) break;
                IItemHandler handler = destination.handler();
                int slot = destination.slot();
                ItemStack existing = handler.getStackInSlot(slot);
                if (!acceptsInsertionSlot(menu, existing, stack, pass) || !handler.isItemValid(slot, stack)) continue;
                ItemStack offered = stack.copyWithCount(remaining);
                ItemStack remainder = handler.insertItem(slot, offered, true);
                if (!isValidRemainder(menu, stack, remaining, remainder)) continue;
                remaining -= offered.getCount() - remainder.getCount();
            }
        }
        return Math.min(requested, stack.getCount()) - remaining;
    }

    static boolean isValidRemainder(StorageManagerGUIMenu menu, ItemStack original, int offeredCount, ItemStack remainder) {
        return remainder.isEmpty()
                || ItemStack.isSameItemSameComponents(original, remainder)
                && remainder.getCount() >= 0 && remainder.getCount() <= offeredCount;
    }

    static boolean acceptsInsertionSlot(StorageManagerGUIMenu menu, ItemStack existing, ItemStack incoming, int pass) {
        boolean empty = existing.isEmpty();
        boolean matches = !empty && ItemStack.isSameItemSameComponents(existing, incoming);
        return TerminalInsertionRules.acceptsSlot(empty, matches, pass);
    }

    static int insertRemoteSlot(StorageManagerGUIMenu menu, IItemHandler handler, int slot, ItemStack carried,
                                int requested, TerminalConnection connection) {
        if (carried.isEmpty() || requested <= 0) return 0;
        if (!filterAllowsInsertion(menu, connection, carried)) return 0;
        ItemStack existing = handler.getStackInSlot(slot);
        if ((!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, carried))
                || !handler.isItemValid(slot, carried)) return 0;
        int offeredCount = Math.min(requested, carried.getCount());
        if (offeredCount <= 0) return 0;

        ItemStack offered = carried.copyWithCount(offeredCount);
        ItemStack simulatedRemainder = handler.insertItem(slot, offered, true);
        if (!isValidRemainder(menu, carried, offeredCount, simulatedRemainder)) return 0;
        int accepted = offeredCount - simulatedRemainder.getCount();
        if (accepted <= 0) return 0;

        ItemStack remainder = handler.insertItem(slot, carried.copyWithCount(accepted), false);
        if (!isValidRemainder(menu, carried, accepted, remainder)) return 0;
        int inserted = accepted - remainder.getCount();
        carried.shrink(inserted);
        return inserted;
    }

    static void returnToRemoteSlot(StorageManagerGUIMenu menu, IItemHandler handler, int slot, ItemStack stack,
                                   TerminalConnection connection) {
        if (stack.isEmpty()) return;
        insertRemoteSlot(menu, handler, slot, stack, stack.getCount(), connection);
        if (!stack.isEmpty() && menu.entity instanceof ServerPlayer player) {
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    static ItemStack extractRemoteSlot(StorageManagerGUIMenu menu, IItemHandler handler, int slot, int requested,
                                       TerminalConnection connection) {
        if (requested <= 0 || slot < 0 || slot >= handler.getSlots()) return ItemStack.EMPTY;
        ItemStack existing = handler.getStackInSlot(slot).copy();
        if (existing.isEmpty()) return ItemStack.EMPTY;
        ItemStack simulated = handler.extractItem(slot, requested, true);
        if (simulated.isEmpty() || !ItemStack.isSameItemSameComponents(existing, simulated)) return ItemStack.EMPTY;
        int amount = Math.min(requested, simulated.getCount());
        if (amount <= 0) return ItemStack.EMPTY;
        ItemStack extracted = handler.extractItem(slot, amount, false);
        if (extracted.isEmpty() || !ItemStack.isSameItemSameComponents(existing, extracted)) {
            returnToRemoteSlot(menu, handler, slot, extracted, connection);
            return ItemStack.EMPTY;
        }
        if (extracted.getCount() > amount) {
            int excessCount = extracted.getCount() - amount;
            ItemStack excess = extracted.copyWithCount(excessCount);
            extracted.shrink(excessCount);
            returnToRemoteSlot(menu, handler, slot, excess, connection);
        }
        return extracted;
    }
}
