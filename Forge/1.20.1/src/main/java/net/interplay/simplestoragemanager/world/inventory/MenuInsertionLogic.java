package net.interplay.simplestoragemanager.world.inventory;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.world.TerminalOriginMemory;
import net.interplay.simplestoragemanager.world.TerminalSavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Shared item-insertion and extraction rules for remote and player inventory handlers. */
final class MenuInsertionLogic {
    private MenuInsertionLogic() {
    }

    // Locked returns merge into matching origin stacks before using empty slots.
    static int insertIntoRememberedOrigins(StorageManagerGUIMenu menu, ItemStack stack, int maximum) {
        if (!(menu.entity instanceof ServerPlayer player) || stack.isEmpty() || maximum <= 0
                || !menu.inventoryLockEnabled(player)) return 0;
        UUID id = menu.terminalId();
        if (id == null) return 0;
        List<TerminalConnection> currentConnections = TerminalSavedData.get(player.serverLevel()).connections(id);
        int inserted = 0;
        List<TerminalConnection> visited = new ArrayList<>();
        for (TerminalOriginMemory.OriginRecord record : TerminalOriginMemory.records(player, id)) {
            if (stack.isEmpty() || inserted >= maximum) break;
            if (!ItemStack.isSameItemSameTags(record.item(), stack)) continue;
            if (visited.stream().anyMatch(connection -> StorageManagerGUIMenu.sameOriginConnection(connection, record.connection()))) {
                continue;
            }
            visited.add(record.connection());
            List<TerminalOriginMemory.OriginRecord> originRecords = TerminalOriginMemory.records(player, id).stream()
                    .filter(candidate -> ItemStack.isSameItemSameTags(candidate.item(), stack)
                            && StorageManagerGUIMenu.sameOriginConnection(candidate.connection(), record.connection()))
                    .toList();
            TerminalConnection current = currentConnections.stream()
                    .filter(connection -> StorageManagerGUIMenu.sameOriginConnection(connection, record.connection()))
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
        // Devolver itens ao inventário de origem ainda está sujeito ao filtro de destino daquela conexão.
        return insertIntoDestinations(menu, stack, requested, destinationsFor(handler, 0, handler.getSlots(), connection));
    }

    static List<StorageManagerGUIMenu.RemoteDestination> displayedDestinations(StorageManagerGUIMenu menu) {
        List<StorageManagerGUIMenu.RemoteDestination> destinations = new ArrayList<>();
        for (StorageManagerGUIMenu.ServerSection section : menu.serverSections) {
            if (!section.searchResults().isEmpty()) {
                for (StorageManagerGUIMenu.SearchEntry entry : section.searchResults()) {
                    addDisplayedDestination(menu, destinations, entry.connection(), entry.slot());
                }
                continue;
            }
            if (section.connection() == null) continue;
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, section.connection(), true);
            InventoryAdapter adapter = resolution.adapter();
            if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null) continue;
            for (int slot = 0; slot < Math.min(section.slotCount(), adapter.getSlots()); slot++) {
                destinations.add(new StorageManagerGUIMenu.RemoteDestination(adapter.handler(), slot, section.connection()));
            }
        }
        return destinations;
    }

    static void addDisplayedDestination(StorageManagerGUIMenu menu,
                                        List<StorageManagerGUIMenu.RemoteDestination> destinations,
                                        TerminalConnection connection, int slot) {
        InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
        InventoryAdapter adapter = resolution.adapter();
        if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null || slot >= adapter.getSlots()) {
            return;
        }
        destinations.add(new StorageManagerGUIMenu.RemoteDestination(adapter.handler(), slot, connection));
    }

    static List<StorageManagerGUIMenu.RemoteDestination> destinationsFor(IItemHandler handler, int start, int end,
                                                                        TerminalConnection connection) {
        List<StorageManagerGUIMenu.RemoteDestination> destinations = new ArrayList<>();
        for (int slot = Math.max(0, start); slot < Math.min(handler.getSlots(), end); slot++) {
            destinations.add(new StorageManagerGUIMenu.RemoteDestination(handler, slot, connection));
        }
        return destinations;
    }

    static int insertIntoDestinations(StorageManagerGUIMenu menu, ItemStack stack, int requested,
                                      List<StorageManagerGUIMenu.RemoteDestination> destinations) {
        return insertIntoDestinations(menu, stack, requested, destinations, false);
    }

    static int insertIntoDestinations(StorageManagerGUIMenu menu, ItemStack stack, int requested,
                                      List<StorageManagerGUIMenu.RemoteDestination> destinations,
                                      boolean emptySlotsOnly) {
        if (stack.isEmpty() || requested <= 0) return 0;
        int inserted = 0;
        int firstPass = emptySlotsOnly ? 1 : 0;
        for (int pass = firstPass; pass < TerminalInsertionRules.PASS_COUNT && inserted < requested; pass++) {
            for (StorageManagerGUIMenu.RemoteDestination destination : destinations) {
                if (inserted >= requested || stack.isEmpty()) break;
                IItemHandler handler = destination.handler();
                int slot = destination.slot();
                ItemStack existing = handler.getStackInSlot(slot);
                if (!acceptsInsertionSlot(existing, stack, pass) || !handler.isItemValid(slot, stack)) continue;
                // Um filtro que nega o item remove o destino da busca: a procura segue para o próximo
                // inventário conectado com slot válido, mantendo a pilha no player apenas quando nenhum
                // slot aceito existir.
                if (!filterAllowsInsertion(menu, destination.connection(), stack)) continue;
                inserted += insertRemoteSlot(menu, handler, slot, stack, requested - inserted,
                        destination.connection());
            }
        }
        return inserted;
    }

    static int simulateIntoDestinations(ItemStack stack, int requested,
                                        List<StorageManagerGUIMenu.RemoteDestination> destinations) {
        if (stack.isEmpty() || requested <= 0) return 0;
        int remaining = Math.min(requested, stack.getCount());
        for (int pass = 0; pass < TerminalInsertionRules.PASS_COUNT && remaining > 0; pass++) {
            for (StorageManagerGUIMenu.RemoteDestination destination : destinations) {
                if (remaining <= 0) break;
                IItemHandler handler = destination.handler();
                int slot = destination.slot();
                ItemStack existing = handler.getStackInSlot(slot);
                if (!acceptsInsertionSlot(existing, stack, pass) || !handler.isItemValid(slot, stack)) continue;
                ItemStack offered = stack.copyWithCount(remaining);
                ItemStack remainder = handler.insertItem(slot, offered, true);
                if (!isValidRemainder(stack, remaining, remainder)) continue;
                remaining -= offered.getCount() - remainder.getCount();
            }
        }
        return Math.min(requested, stack.getCount()) - remaining;
    }

    static boolean acceptsInsertionSlot(ItemStack existing, ItemStack incoming, int pass) {
        boolean empty = existing.isEmpty();
        boolean matches = !empty && ItemStack.isSameItemSameTags(existing, incoming);
        return TerminalInsertionRules.acceptsSlot(empty, matches, pass);
    }

    static boolean isValidRemainder(ItemStack original, int offeredCount, ItemStack remainder) {
        return remainder.isEmpty()
                || ItemStack.isSameItemSameTags(original, remainder)
                && remainder.getCount() >= 0 && remainder.getCount() <= offeredCount;
    }

    static int insertRemoteSlot(StorageManagerGUIMenu menu, IItemHandler handler, int slot, ItemStack carried,
                                int requested, TerminalConnection connection) {
        if (carried.isEmpty() || requested <= 0) return 0;
        if (!filterAllowsInsertion(menu, connection, carried)) return 0;
        ItemStack existing = handler.getStackInSlot(slot);
        if ((!existing.isEmpty() && !ItemStack.isSameItemSameTags(existing, carried))
                || !handler.isItemValid(slot, carried)) return 0;
        int offeredCount = Math.min(requested, carried.getCount());
        if (offeredCount <= 0) return 0;

        ItemStack offered = carried.copyWithCount(offeredCount);
        ItemStack simulatedRemainder = handler.insertItem(slot, offered, true);
        if (!isValidRemainder(carried, offeredCount, simulatedRemainder)) return 0;
        int accepted = offeredCount - simulatedRemainder.getCount();
        if (accepted <= 0) return 0;

        ItemStack remainder = handler.insertItem(slot, carried.copyWithCount(accepted), false);
        if (!isValidRemainder(carried, accepted, remainder)) return 0;
        int inserted = accepted - remainder.getCount();
        carried.shrink(inserted);
        return inserted;
    }

    static boolean filterAllowsInsertion(StorageManagerGUIMenu menu, TerminalConnection connection, ItemStack stack) {
        if (stack.isEmpty() || connection == null) return true;
        InventoryFilterLogic.FilterConfig config = TerminalSavedData.get((ServerLevel) menu.world)
                .getFilterConfig(connection.connectionId());
        return InventoryFilterLogic.isInsertAllowed(config, stack);
    }

    static void returnToRemoteSlot(StorageManagerGUIMenu menu, IItemHandler handler, int slot, ItemStack stack,
                                   TerminalConnection connection) {
        if (stack.isEmpty()) return;
        // Devolver itens ao inventário de origem ainda está sujeito ao filtro de destino daquela conexão.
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
        if (simulated.isEmpty() || !ItemStack.isSameItemSameTags(existing, simulated)) return ItemStack.EMPTY;
        int amount = Math.min(requested, simulated.getCount());
        if (amount <= 0) return ItemStack.EMPTY;
        ItemStack extracted = handler.extractItem(slot, amount, false);
        if (extracted.isEmpty() || !ItemStack.isSameItemSameTags(existing, extracted)) {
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

    static boolean canAcceptRemoteSlot(IItemHandler handler, int slot, ItemStack stack) {
        ItemStack existing = handler.getStackInSlot(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameTags(existing, stack)) return false;
        if (!handler.isItemValid(slot, stack)) return false;
        ItemStack simulatedRemainder = handler.insertItem(slot, stack.copyWithCount(1), true);
        return isValidRemainder(stack, 1, simulatedRemainder)
                && simulatedRemainder.getCount() == 0;
    }

    static boolean moveRemoteToPlayer(StorageManagerGUIMenu menu, ServerPlayer player,
                                      InventoryAdapter adapter, int slot) {
        IItemHandler sourceHandler = adapter.handler();
        ItemStack source = sourceHandler.getStackInSlot(slot).copy();
        if (source.isEmpty()) return false;
        int requested = TerminalInsertionRules.shiftExtractionCount(
                source.getCount(), source.getMaxStackSize());
        ItemStack simulatedExtraction = sourceHandler.extractItem(slot, requested, true);
        if (!ItemStack.isSameItemSameTags(source, simulatedExtraction) || simulatedExtraction.isEmpty()) {
            return false;
        }

        int playerCapacity = simulatePlayerInsertion(menu, simulatedExtraction,
                Math.min(requested, simulatedExtraction.getCount()));
        int amount = TerminalInsertionRules.confirmedTransferCount(
                requested, simulatedExtraction.getCount(), playerCapacity);
        if (amount <= 0) return false;

        ItemStack extracted = extractRemoteSlot(menu, sourceHandler, slot, amount, adapter.connection());
        if (!ItemStack.isSameItemSameTags(source, extracted) || extracted.isEmpty()) {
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

    private static int simulatePlayerInsertion(StorageManagerGUIMenu menu, ItemStack stack, int requested) {
        int inserted = simulateIntoPlayerRange(menu, stack, requested, menu.mainInventoryStart, menu.hotbarStart);
        return inserted + simulateIntoPlayerRange(menu, stack, requested - inserted,
                menu.hotbarStart, menu.hotbarStart + 9);
    }

    private static int simulateIntoPlayerRange(StorageManagerGUIMenu menu, ItemStack stack, int requested,
                                               int start, int end) {
        if (stack.isEmpty() || requested <= 0) return 0;
        // Player inventory ranges are not remote connections, so no filter applies.
        IItemHandler handler = MenuCraftingLogic.playerRangeHandler(menu, start, end, stack);
        List<StorageManagerGUIMenu.RemoteDestination> destinations =
                destinationsFor(handler, 0, end - start, null);
        return simulateIntoDestinations(stack, requested, destinations);
    }
}
