package net.interplay.simplestoragemanager.world.inventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;

import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.integration.SophisticatedStorageManualClicks;
import net.interplay.simplestoragemanager.integration.StorageDrawersManualClicks;
import net.interplay.simplestoragemanager.logic.ManualExtractionRules;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.world.TerminalOriginMemory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Authoritative click and drag handling for remote inventory slots. */
final class MenuTransferLogic {
    private MenuTransferLogic() {
    }

    static void handleStorageClick(StorageManagerGUIMenu menu, ServerPlayer player,
                                   TerminalStorageClickPayload click) {
        if (menu.world.isClientSide || !menu.stillValid(player)) return;
        long sequence = click.operationSequence();
        if (sequence > 0 && sequence <= menu.lastOperationSequence) {
            if (sequence == menu.lastOperationSequence) MenuConnectionLogic.refreshServerView(menu, true);
            return;
        }
        if (sequence > 0) menu.lastOperationSequence = sequence;
        handleStorageClickValidated(menu, player, click);
        menu.broadcastChanges();
        menu.broadcastFullState();
        MenuConnectionLogic.refreshServerView(menu, sequence > 0);
    }

    private static void handleStorageClickValidated(StorageManagerGUIMenu menu, ServerPlayer player,
                                                    TerminalStorageClickPayload click) {
        if (click.button() < 0 || click.button() > 2 || click.menuDragSlots().size() > 256
                || click.dragTargets().size() > 256 || click.shift() && click.button() != 0) return;
        boolean menuDrag = !click.menuDragSlots().isEmpty();
        boolean remoteDrag = !click.dragTargets().isEmpty();
        if (menuDrag && (click.shift()
                ? click.button() != 0
                : click.button() != 2 || !player.getAbilities().instabuild)) return;
        if (menuDrag || remoteDrag) {
            if (remoteDrag) {
                if (!validRemoteTarget(menu, click.section(), click.slot())
                        || !menu.canUseConnectedInventories(player, true)) return;
            }
            if (menuDrag) {
                if (click.shift()) MenuShiftDragLogic.handleMenuShiftDrag(menu, player, click.menuDragSlots(),
                        click.shiftDragPreviewRequestId());
                else handleCreativeMenuDrag(menu, player, click.menuDragSlots());
            }
            if (remoteDrag) {
                if (click.shift()) handleRemoteShiftDrag(menu, player, click);
                else handleRemoteDrag(menu, player, click);
            }
            return;
        }
        if (!validRemoteTarget(menu, click.section(), click.slot()) || !menu.canUseConnectedInventories(player, true)) return;
        if (click.button() == 2 && !player.getAbilities().instabuild) return;
        StorageManagerGUIMenu.ServerSection section = menu.serverSections.get(click.section());
        TerminalConnection connection = section.connection();
        int handlerSlot = click.slot();
        if (!section.searchResults().isEmpty()) {
            StorageManagerGUIMenu.SearchEntry entry = section.searchResults().get(click.slot());
            connection = entry.connection();
            handlerSlot = entry.slot();
        }
        if (connection == null) return;
        InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
        InventoryAdapter adapter = resolution.adapter();
        if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null
                || handlerSlot >= adapter.getSlots()) return;
        if (click.shift()) {
            MenuInsertionLogic.moveRemoteToPlayer(menu, player, adapter, handlerSlot);
        } else {
            clickRemote(menu, adapter, handlerSlot, click.button());
        }
    }

    static boolean validRemoteTarget(StorageManagerGUIMenu menu, int section, int slot) {
        return section >= 0 && section < menu.serverSections.size()
                && slot >= 0 && slot < menu.serverSections.get(section).slotCount();
    }

    private static void handleCreativeMenuDrag(StorageManagerGUIMenu menu, ServerPlayer player, List<Integer> dragSlots) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || !player.getAbilities().instabuild) return;
        Set<Integer> seen = new HashSet<>();
        for (int index : dragSlots) {
            if (seen.size() >= 256 || !seen.add(index) || index < 0 || index >= menu.slots.size()) continue;
            Slot slot = menu.slots.get(index);
            if (menu.isTerminalSlot(index) || !menu.canDragTo(slot) || !slot.mayPlace(carried)) continue;
            ItemStack existing = slot.getItem();
            if (!existing.isEmpty() && !ItemStack.isSameItemSameTags(existing, carried)) continue;
            int count = Math.min(carried.getCount(), TerminalInsertionRules.creativeCopyLimit(
                    carried.getMaxStackSize(), slot.getMaxStackSize(carried)));
            if (count <= (existing.isEmpty() ? 0 : existing.getCount())) continue;
            slot.setByPlayer(carried.copyWithCount(count));
            slot.setChanged();
        }
    }

    // Apply origin-lock routing before the ordinary clicked-slot operation.
    private static void clickRemote(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot, int button) {
        ItemStack carried = menu.getCarried();
        if (button != 2 && !carried.isEmpty() && menu.entity instanceof ServerPlayer player
                && menu.inventoryLockEnabled(player)) {
            UUID id = menu.terminalId();
            if (id != null) {
                List<TerminalOriginMemory.OriginRecord> matchingOrigins = matchingOriginRecords(menu, player, id, carried);
                if (!matchingOrigins.isEmpty()) {
                    boolean sameOrigin = matchingOrigins.stream()
                            .anyMatch(record -> StorageManagerGUIMenu.sameOriginConnection(adapter.connection(), record.connection()));
                    if (sameOrigin) {
                        int inserted = clickRemoteAtSlot(menu, adapter, slot, button);
                        consumeOriginRecords(menu, player, id, matchingOrigins, inserted);
                        return;
                    }

                    ItemStack itemType = carried.copyWithCount(1);
                    ItemStack originInsert = button == 1 ? carried.copy() : carried;
                    int returnedToOrigin = MenuInsertionLogic.insertIntoRememberedOrigins(
                            menu, originInsert, button == 1 ? 1 : carried.getCount());
                    if (button == 1 && returnedToOrigin > 0) {
                        carried.shrink(returnedToOrigin);
                        menu.setCarried(carried);
                        return;
                    }
                    if (carried.isEmpty()) {
                        menu.setCarried(carried);
                        return;
                    }
                    int inserted = clickRemoteAtSlot(menu, adapter, slot, button);
                    consumeMatchingOriginRecords(menu, player, id, itemType, inserted);
                    return;
                }
            }
        }
        clickRemoteAtSlot(menu, adapter, slot, button);
    }

    static List<TerminalOriginMemory.OriginRecord> matchingOriginRecords(StorageManagerGUIMenu menu,
                                                                         ServerPlayer player, UUID id, ItemStack stack) {
        return TerminalOriginMemory.records(player, id).stream()
                .filter(record -> ItemStack.isSameItemSameTags(record.item(), stack))
                .toList();
    }

    static void consumeOriginRecords(StorageManagerGUIMenu menu, ServerPlayer player, UUID id,
                                     List<TerminalOriginMemory.OriginRecord> records, int count) {
        int remaining = count;
        for (TerminalOriginMemory.OriginRecord record : records) {
            if (remaining <= 0) break;
            int consumed = Math.min(remaining, record.remaining());
            if (consumed <= 0) continue;
            TerminalOriginMemory.consume(player, id, record.id(), consumed);
            remaining -= consumed;
        }
    }

    static void consumeMatchingOriginRecords(StorageManagerGUIMenu menu, ServerPlayer player, UUID id,
                                             ItemStack stack, int count) {
        if (count <= 0 || stack.isEmpty()) return;
        consumeOriginRecords(menu, player, id, matchingOriginRecords(menu, player, id, stack), count);
    }

    static void discardOriginRecords(StorageManagerGUIMenu menu, ServerPlayer player, UUID id,
                                     List<TerminalOriginMemory.OriginRecord> records) {
        for (TerminalOriginMemory.OriginRecord record : records) {
            TerminalOriginMemory.discard(player, id, record.id());
        }
    }

    // Manual clicks retain vanilla left/right behavior on the requested remote slot.
    private static int clickRemoteAtSlot(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot, int button) {
        IItemHandler handler = adapter.handler();
        ItemStack carried = menu.getCarried();
        if (button == 2) {
            if (!menu.entity.getAbilities().instabuild) return 0;
            ItemStack existing = handler.getStackInSlot(slot);
            if (!existing.isEmpty()) menu.setCarried(existing.copyWithCount(existing.getMaxStackSize()));
            return 0;
        }
        if (!carried.isEmpty() && supportsSophisticatedManualClick(menu, adapter, slot)) {
            if (!MenuInsertionLogic.filterAllowsInsertion(menu, adapter.connection(), carried)) return 0;
            ItemStack existing = handler.getStackInSlot(slot);
            if (button == 0 && !existing.isEmpty()) {
                if (ItemStack.isSameItemSameTags(existing, carried)) {
                    // Same item: the real slot capacity decides. With room, insert and sum the
                    // quantities; when the slot is full, end the operation without inserting or
                    // swapping. Extraction keeps its own flow, which only runs with an empty cursor.
                    if (SophisticatedStorageManualClicks.simulatedCapacity(menu.world, adapter, slot, carried) > 0) {
                        int requested = ManualInsertionRules.clickRequest(carried.getCount(), button == 1);
                        int inserted = SophisticatedStorageManualClicks.insert(menu.world, adapter, slot, carried, requested);
                        menu.setCarried(carried);
                        return Math.max(0, inserted);
                    }
                    return 0;
                }
                // Different item: swap only when the slot holds a single full stack or less.
                if (existing.getCount() <= existing.getMaxStackSize()) {
                    return swapRemoteSlot(menu, adapter, slot, carried, button);
                }
                return 0;
            }
            int requested = ManualInsertionRules.clickRequest(carried.getCount(), button == 1);
            int inserted = SophisticatedStorageManualClicks.insert(menu.world, adapter, slot, carried, requested);
            menu.setCarried(carried);
            return Math.max(0, inserted);
        }
        if (!carried.isEmpty() && supportsStorageDrawersManualClick(menu, adapter, slot)) {
            if (!MenuInsertionLogic.filterAllowsInsertion(menu, adapter.connection(), carried)) return 0;
            ItemStack existing = handler.getStackInSlot(slot);
            if (button == 0 && !existing.isEmpty()) {
                if (ItemStack.isSameItemSameTags(existing, carried)) {
                    // Same item: the real slot capacity decides. With room, insert and sum the
                    // quantities; when the slot is full, end the operation without inserting or
                    // swapping. Extraction keeps its own flow, which only runs with an empty cursor.
                    if (StorageDrawersManualClicks.simulatedCapacity(menu.world, adapter, slot, carried) > 0) {
                        int requested = ManualInsertionRules.clickRequest(carried.getCount(), button == 1);
                        int inserted = StorageDrawersManualClicks.insert(menu.world, adapter, slot, carried, requested);
                        menu.setCarried(carried);
                        return Math.max(0, inserted);
                    }
                    return 0;
                }
                // Different item: swap only when the slot holds a single full stack or less.
                if (existing.getCount() <= existing.getMaxStackSize()) {
                    return swapRemoteSlot(menu, adapter, slot, carried, button);
                }
                return 0;
            }
            int requested = ManualInsertionRules.clickRequest(carried.getCount(), button == 1);
            int inserted = StorageDrawersManualClicks.insert(menu.world, adapter, slot, carried, requested);
            menu.setCarried(carried);
            return Math.max(0, inserted);
        }
        if (carried.isEmpty()) {
            ItemStack existing = handler.getStackInSlot(slot);
            if (existing.isEmpty()) return 0;
            int amount = button == 1
                    ? ManualExtractionRules.rightClickAmount(existing.getCount(), existing.getMaxStackSize())
                    : TerminalInsertionRules.extractionCount(existing.getCount(), existing.getMaxStackSize(), false);
            int cursorCapacity = existing.getMaxStackSize();
            int extractedCount = Math.min(amount, cursorCapacity);
            ItemStack extracted = MenuInsertionLogic.extractRemoteSlot(menu, handler, slot, extractedCount, adapter.connection());
            if (extracted.isEmpty()) return 0;
            menu.recordExtraction((ServerPlayer) menu.entity, adapter.connection(), slot, extracted);
            menu.setCarried(extracted);
            return 0;
        }
        ItemStack existing = handler.getStackInSlot(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameTags(existing, carried)) {
            return swapRemoteSlot(menu, adapter, slot, carried, button);
        }
        int requested = button == 1 ? 1 : carried.getCount();
        int inserted = MenuInsertionLogic.insertRemoteSlot(menu, handler, slot, carried, requested, adapter.connection());
        menu.setCarried(carried);
        return inserted;
    }

    private static int swapRemoteSlot(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot,
                                      ItemStack carried, int button) {
        IItemHandler handler = adapter.handler();
        ItemStack existing = handler.getStackInSlot(slot).copy();
        if (button == 1 && (carried.getCount() != 1 || existing.getCount() != 1)) return 0;
        if (button == 0 && supportsSophisticatedManualClick(menu, adapter, slot)) {
            return swapSophisticatedRemoteSlot(menu, adapter, slot, handler, carried, existing);
        }
        if (!handler.isItemValid(slot, carried)
                || carried.getCount() > Math.min(handler.getSlotLimit(slot), carried.getMaxStackSize())
                || existing.getCount() > existing.getMaxStackSize()) return 0;
        ItemStack simulated = handler.extractItem(slot, existing.getCount(), true);
        if (!ItemStack.isSameItemSameTags(existing, simulated)
                || simulated.getCount() != existing.getCount()) return 0;

        ItemStack extracted = MenuInsertionLogic.extractRemoteSlot(menu, handler, slot, existing.getCount(), adapter.connection());
        if (!ItemStack.isSameItemSameTags(existing, extracted)
                || extracted.getCount() != existing.getCount()) {
            MenuInsertionLogic.returnToRemoteSlot(menu, handler, slot, extracted, adapter.connection());
            return 0;
        }

        ItemStack incoming = carried.copy();
        int inserted = MenuInsertionLogic.insertRemoteSlot(menu, handler, slot, incoming, incoming.getCount(), adapter.connection());
        if (inserted != carried.getCount()) {
            if (inserted > 0) MenuInsertionLogic.extractRemoteSlot(menu, handler, slot, inserted, adapter.connection());
            MenuInsertionLogic.returnToRemoteSlot(menu, handler, slot, extracted, adapter.connection());
            return 0;
        }

        menu.recordExtraction((ServerPlayer) menu.entity, adapter.connection(), slot, extracted);
        menu.setCarried(extracted);
        return inserted;
    }

    private static int swapSophisticatedRemoteSlot(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot,
                                                   IItemHandler handler, ItemStack carried, ItemStack existing) {
        if (carried.getCount() > Math.min(handler.getSlotLimit(slot), carried.getMaxStackSize())
                || existing.getCount() > existing.getMaxStackSize()) return 0;
        ItemStack simulated = handler.extractItem(slot, existing.getCount(), true);
        if (!ItemStack.isSameItemSameTags(existing, simulated)
                || simulated.getCount() != existing.getCount()) return 0;

        ItemStack extracted = MenuInsertionLogic.extractRemoteSlot(menu, handler, slot, existing.getCount(), adapter.connection());
        if (!ItemStack.isSameItemSameTags(existing, extracted)
                || extracted.getCount() != existing.getCount()) {
            if (!extracted.isEmpty()) {
                if (!SophisticatedStorageManualClicks.restore(menu.world, adapter, slot, existing)) {
                    menu.recordExtraction((ServerPlayer) menu.entity, adapter.connection(), slot, extracted);
                    ((ServerPlayer) menu.entity).getInventory().placeItemBackInInventory(extracted);
                }
            }
            return 0;
        }

        ItemStack incoming = carried.copy();
        int inserted = SophisticatedStorageManualClicks.insert(
                menu.world, adapter, slot, incoming, incoming.getCount());
        if (inserted == carried.getCount()) {
            menu.recordExtraction((ServerPlayer) menu.entity, adapter.connection(), slot, extracted);
            menu.setCarried(extracted);
            return inserted;
        }

        if (SophisticatedStorageManualClicks.restore(menu.world, adapter, slot, existing)) return 0;

        ItemStack current = handler.getStackInSlot(slot);
        int cursorDebit = ItemStack.isSameItemSameTags(current, carried)
                ? Math.min(carried.getCount(), current.getCount()) : 0;
        if (cursorDebit > 0) carried.shrink(cursorDebit);
        menu.recordExtraction((ServerPlayer) menu.entity, adapter.connection(), slot, extracted);
        ((ServerPlayer) menu.entity).getInventory().placeItemBackInInventory(extracted);
        menu.setCarried(carried);
        return cursorDebit;
    }

    static boolean supportsSophisticatedManualClick(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot) {
        return (ModList.get().isLoaded("sophisticatedstorage")
                || ModList.get().isLoaded("sophisticatedbackpacks"))
                && SophisticatedStorageManualClicks.supports(menu.world, adapter, slot);
    }

    static boolean supportsStorageDrawersManualClick(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot) {
        return ModList.get().isLoaded("storagedrawers")
                && StorageDrawersManualClicks.supports(menu.world, adapter, slot);
    }

    private static int manualRemoteCapacity(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot,
                                            ItemStack carried) {
        if (supportsSophisticatedManualClick(menu, adapter, slot)) {
            return SophisticatedStorageManualClicks.simulatedCapacity(menu.world, adapter, slot, carried);
        }
        if (supportsStorageDrawersManualClick(menu, adapter, slot)) {
            return StorageDrawersManualClicks.simulatedCapacity(menu.world, adapter, slot, carried);
        }
        return 0;
    }

    // Locked terminals: a manual drag without shift may only start inside the origin
    // inventory of the cursor stack; starts elsewhere are cancelled before execution.
    private static boolean isOriginLockedDragStartAllowed(StorageManagerGUIMenu menu, ServerPlayer player,
                                                          ItemStack carried,
                                                          List<TerminalStorageClickPayload.SlotTarget> dragTargets) {
        if (carried.isEmpty() || dragTargets.isEmpty() || !menu.inventoryLockEnabled(player)) return true;
        List<TerminalOriginMemory.OriginRecord> origins = TerminalOriginMemory.records(player, menu.terminalId()).stream()
                .filter(record -> ItemStack.isSameItemSameTags(record.item(), carried))
                .toList();
        if (origins.isEmpty()) return true;
        TerminalConnection startConnection = dragStartConnection(menu, dragTargets.get(0));
        boolean startInOrigin = startConnection != null && origins.stream()
                .anyMatch(record -> StorageManagerGUIMenu.sameOriginConnection(startConnection, record.connection()));
        return ManualInsertionRules.isOriginDragStartAllowed(true, !origins.isEmpty(), startInOrigin);
    }

    private static TerminalConnection dragStartConnection(StorageManagerGUIMenu menu,
                                                          TerminalStorageClickPayload.SlotTarget target) {
        if (target.section() < 0 || target.section() >= menu.serverSections.size()) return null;
        StorageManagerGUIMenu.ServerSection section = menu.serverSections.get(target.section());
        if (target.slot() < 0 || target.slot() >= section.slotCount()) return null;
        TerminalConnection connection = section.connection();
        if (!section.searchResults().isEmpty()) {
            StorageManagerGUIMenu.SearchEntry entry = section.searchResults().get(target.slot());
            connection = entry.connection();
        }
        return connection;
    }

    // Remote drag targets are resolved and mutated as one server-side operation.
    private static void handleRemoteDrag(StorageManagerGUIMenu menu, ServerPlayer player,
                                         TerminalStorageClickPayload click) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) return;
        boolean creativeFill = click.button() == 2;
        if (creativeFill && !player.getAbilities().instabuild) return;
        if (!creativeFill && !click.shift()
                && !isOriginLockedDragStartAllowed(menu, player, carried, click.dragTargets())) {
            return;
        }
        int requested = click.button() == 1
                ? Math.min(carried.getCount(), click.dragTargets().size()) : carried.getCount();
        ItemStack itemType = carried.copyWithCount(1);

        List<StorageManagerGUIMenu.RemoteDestination> destinations = new ArrayList<>();
        List<StorageManagerGUIMenu.ManualRemoteDestination> manualDestinations = new ArrayList<>();
        Set<TerminalStorageClickPayload.SlotTarget> seen = new HashSet<>();
        boolean targetsOrigin = false;
        boolean hasDirectManualDestination = false;
        List<TerminalOriginMemory.OriginRecord> matchingOrigins = menu.inventoryLockEnabled(player)
                ? matchingOriginRecords(menu, player, menu.terminalId(), carried) : List.of();
        for (TerminalStorageClickPayload.SlotTarget target : click.dragTargets()) {
            if (destinations.size() >= 256 || !seen.add(target)
                    || target.section() < 0 || target.section() >= menu.serverSections.size()) continue;
            StorageManagerGUIMenu.ServerSection section = menu.serverSections.get(target.section());
            if (target.slot() < 0 || target.slot() >= section.slotCount()) continue;

            TerminalConnection connection = section.connection();
            int handlerSlot = target.slot();
            if (!section.searchResults().isEmpty()) {
                StorageManagerGUIMenu.SearchEntry entry = section.searchResults().get(target.slot());
                connection = entry.connection();
                handlerSlot = entry.slot();
            }
            if (connection == null) continue;
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
            InventoryAdapter adapter = resolution.adapter();
            if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null
                    || handlerSlot < 0 || handlerSlot >= adapter.getSlots()) continue;
            if (!MenuInsertionLogic.filterAllowsInsertion(menu, connection, carried)) continue;
            boolean directManual = supportsSophisticatedManualClick(menu, adapter, handlerSlot)
                    || supportsStorageDrawersManualClick(menu, adapter, handlerSlot);
            int capacity = directManual
                    ? manualRemoteCapacity(menu, adapter, handlerSlot, carried)
                    : MenuInsertionLogic.canAcceptRemoteSlot(adapter.handler(), handlerSlot, carried) ? carried.getCount() : 0;
            if (capacity <= 0) continue;
            TerminalConnection targetConnection = connection;
            if (matchingOrigins.stream()
                    .anyMatch(record -> StorageManagerGUIMenu.sameOriginConnection(targetConnection, record.connection()))) {
                targetsOrigin = true;
            }
            destinations.add(new StorageManagerGUIMenu.RemoteDestination(adapter.handler(), handlerSlot, connection));
            manualDestinations.add(new StorageManagerGUIMenu.ManualRemoteDestination(adapter, handlerSlot, directManual, capacity));
            hasDirectManualDestination |= directManual;
        }

        int originInserted = 0;
        if (!creativeFill && !targetsOrigin) {
            originInserted = MenuInsertionLogic.insertIntoRememberedOrigins(menu, carried, requested);
        }

        if (destinations.isEmpty()) {
            menu.setCarried(carried);
            return;
        }
        if (creativeFill) {
            for (StorageManagerGUIMenu.ManualRemoteDestination destination : manualDestinations) {
                fillRemoteSlotCreative(menu, destination, carried);
            }
        } else {
            int distributionBudget = Math.max(0, requested - originInserted);
            int remoteInserted = 0;
            List<Integer> capacities = new ArrayList<>(manualDestinations.size());
            for (StorageManagerGUIMenu.ManualRemoteDestination destination : manualDestinations) {
                capacities.add(destination.directManual()
                        ? destination.capacity() : distributionBudget);
            }
            ManualInsertionRules.DragPlan plan = ManualInsertionRules.planDrag(
                    distributionBudget, capacities, click.button() == 1);
            if (click.button() == 1) {
                for (int i = 0; i < destinations.size(); i++) {
                    if (distributionBudget <= 0 || carried.isEmpty()) break;
                    StorageManagerGUIMenu.ManualRemoteDestination destination = manualDestinations.get(i);
                    int amount = plan.insertions().get(i);
                    if (amount <= 0) continue;
                    int inserted = hasDirectManualDestination
                            ? insertManualRemoteSlot(menu, destination, carried, amount)
                            : MenuInsertionLogic.insertRemoteSlot(menu, destinations.get(i).handler(), destination.slot(), carried, amount,
                            null);
                    distributionBudget -= inserted;
                    remoteInserted += inserted;
                }
            } else {
                for (int i = 0; i < destinations.size(); i++) {
                    if (carried.isEmpty() || distributionBudget <= 0) break;
                    StorageManagerGUIMenu.ManualRemoteDestination destination = manualDestinations.get(i);
                    int amount = plan.insertions().get(i);
                    if (amount <= 0) continue;
                    int requestedAmount = Math.min(amount, distributionBudget);
                    int inserted = hasDirectManualDestination
                            ? insertManualRemoteSlot(menu, destination, carried, requestedAmount)
                            : MenuInsertionLogic.insertRemoteSlot(menu, destinations.get(i).handler(), destination.slot(),
                            carried, requestedAmount, null);
                    distributionBudget -= inserted;
                    remoteInserted += inserted;
                }
            }
            if (remoteInserted > 0) {
                consumeMatchingOriginRecords(menu, player, menu.terminalId(), itemType, remoteInserted);
            }
        }
        menu.setCarried(carried);
    }

    private static int insertManualRemoteSlot(StorageManagerGUIMenu menu,
                                              StorageManagerGUIMenu.ManualRemoteDestination destination,
                                              ItemStack carried, int requested) {
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, destination.adapter().connection(), carried)) return 0;
        if (supportsSophisticatedManualClick(menu, destination.adapter(), destination.slot())) {
            return Math.max(0, SophisticatedStorageManualClicks.insert(
                    menu.world, destination.adapter(), destination.slot(), carried, requested));
        }
        if (supportsStorageDrawersManualClick(menu, destination.adapter(), destination.slot())) {
            return Math.max(0, StorageDrawersManualClicks.insert(
                    menu.world, destination.adapter(), destination.slot(), carried, requested));
        }
        return MenuInsertionLogic.insertRemoteSlot(menu, destination.adapter().handler(), destination.slot(),
                carried, requested, destination.adapter().connection());
    }

    private static void handleRemoteShiftDrag(StorageManagerGUIMenu menu, ServerPlayer player,
                                              TerminalStorageClickPayload click) {
        Set<TerminalStorageClickPayload.SlotTarget> seen = new HashSet<>();
        for (TerminalStorageClickPayload.SlotTarget target : click.dragTargets()) {
            if (seen.size() >= 256 || !seen.add(target)
                    || target.section() < 0 || target.section() >= menu.serverSections.size()) continue;
            StorageManagerGUIMenu.ServerSection section = menu.serverSections.get(target.section());
            if (target.slot() < 0 || target.slot() >= section.slotCount()) continue;
            TerminalConnection connection = section.connection();
            int handlerSlot = target.slot();
            if (!section.searchResults().isEmpty()) {
                StorageManagerGUIMenu.SearchEntry entry = section.searchResults().get(target.slot());
                connection = entry.connection();
                handlerSlot = entry.slot();
            }
            if (connection == null) continue;
            InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
            if (resolution.status() == ConnectionStatus.AVAILABLE && resolution.adapter() != null
                    && handlerSlot < resolution.adapter().getSlots()) {
                InventoryAdapter adapter = resolution.adapter();
                if (!adapter.handler().getStackInSlot(handlerSlot).isEmpty()
                        && !MenuInsertionLogic.moveRemoteToPlayer(menu, player, adapter, handlerSlot)) break;
            }
        }
    }

    private static void fillRemoteSlotCreative(StorageManagerGUIMenu menu,
                                               StorageManagerGUIMenu.ManualRemoteDestination destination, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, destination.adapter().connection(), stack)) return;
        IItemHandler handler = destination.adapter().handler();
        int slot = destination.slot();
        ItemStack existing = handler.getStackInSlot(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameTags(existing, stack)) return;
        int limit = TerminalInsertionRules.creativeCopyLimit(
                stack.getMaxStackSize(), handler.getSlotLimit(slot));
        int capacity = Math.max(0, limit - (existing.isEmpty() ? 0 : existing.getCount()));
        if (capacity <= 0) return;
        ItemStack offered = stack.copyWithCount(capacity);
        if (supportsSophisticatedManualClick(menu, destination.adapter(), slot)) {
            SophisticatedStorageManualClicks.insert(menu.world, destination.adapter(), slot, offered, capacity);
        } else if (supportsStorageDrawersManualClick(menu, destination.adapter(), slot)) {
            StorageDrawersManualClicks.insert(menu.world, destination.adapter(), slot, offered, capacity);
        } else {
            MenuInsertionLogic.insertRemoteSlot(menu, handler, slot, offered, capacity, destination.adapter().connection());
        }
    }
}
