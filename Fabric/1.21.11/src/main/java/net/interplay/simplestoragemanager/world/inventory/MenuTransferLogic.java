package net.interplay.simplestoragemanager.world.inventory;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundSource;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.interplay.simplestoragemanager.access.InventoryAccess;
import net.interplay.simplestoragemanager.access.AccessRule;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.access.InventoryAdapter;
import net.interplay.simplestoragemanager.access.MultiblockDiscovery;
import net.interplay.simplestoragemanager.data.TerminalConnection;
import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.item.inventory.StorageManagerInventoryCapability;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.InventoryOrganizerLogic;
import net.interplay.simplestoragemanager.logic.StorageSearch;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.logic.ShiftDragInsertionRules;
import net.interplay.simplestoragemanager.logic.ShiftDragPlanner;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.interplay.simplestoragemanager.logic.ManualExtractionRules;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.logic.UpgradeAccessRules;
import net.interplay.simplestoragemanager.logic.TerminalOwnershipRules;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.world.TerminalSavedData;
import net.interplay.simplestoragemanager.world.TerminalOriginMemory;
import net.interplay.simplestoragemanager.integration.StorageDrawersManualClicks;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModMenus;
import net.interplay.simplestoragemanager.client.gui.TerminalScreenLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu.*;

/** Responsibilities extracted from {@link StorageManagerGUIMenu} (Fabric 1.21.8). */
final class MenuTransferLogic {
    private MenuTransferLogic() { }

    static void handleStorageClick(StorageManagerGUIMenu menu, ServerPlayer player, TerminalStorageClickPayload click) {
        if (menu.world.isClientSide() || !menu.stillValid(player)) return;
        long sequence = click.operationSequence();
        if (sequence > 0 && sequence <= menu.lastOperationSequence) {
        if (sequence == menu.lastOperationSequence) MenuConnectionLogic.refreshServerView(menu, true);
        return;
        }
        if (sequence > 0) menu.lastOperationSequence = sequence;
        MenuTransferLogic.handleStorageClickValidated(menu, player, click);
        menu.broadcastChanges();
        menu.broadcastFullState();
        MenuConnectionLogic.refreshServerView(menu, sequence > 0);

    }

    static void handleStorageClickValidated(StorageManagerGUIMenu menu, ServerPlayer player, TerminalStorageClickPayload click) {
        if (click.button() < 0 || click.button() > 2 || click.menuDragSlots().size() > 256
        || click.dragTargets().size() > 256 || click.shift() && click.button() != 0) return;
        boolean menuDrag = !click.menuDragSlots().isEmpty();
        boolean remoteDrag = !click.dragTargets().isEmpty();
        if (menuDrag && (click.shift()
        ? click.button() != 0
        : click.button() != 2 || !player.getAbilities().instabuild)) return;
        if (menuDrag || remoteDrag) {
        if (remoteDrag) {
        if (!MenuTransferLogic.validRemoteTarget(menu, click.section(), click.slot())
        || !menu.canUseConnectedInventories(player, true)) return;
        }
        if (menuDrag) {
        if (click.shift()) MenuShiftDragLogic.handleMenuShiftDrag(menu, player, click.menuDragSlots(), click.shiftDragPreviewRequestId());
        else MenuTransferLogic.handleCreativeMenuDrag(menu, player, click.menuDragSlots());
        }
        if (remoteDrag) {
        if (click.shift()) MenuTransferLogic.handleRemoteShiftDrag(menu, player, click);
        else MenuTransferLogic.handleRemoteDrag(menu, player, click);
        }
        return;
        }
        if (!MenuTransferLogic.validRemoteTarget(menu, click.section(), click.slot()) || !menu.canUseConnectedInventories(player, true)) return;
        if (click.button() == 2 && !player.getAbilities().instabuild) return;
        ServerSection section = menu.serverSections.get(click.section());
        TerminalConnection connection = section.connection();
        int handlerSlot = click.slot();
        if (!section.searchResults().isEmpty()) {
        SearchEntry entry = section.searchResults().get(click.slot());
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
        MenuTransferLogic.clickRemote(menu, adapter, handlerSlot, click.button());
        }

    }

    static boolean validRemoteTarget(StorageManagerGUIMenu menu, int section, int slot) {
        return section >= 0 && section < menu.serverSections.size()
        && slot >= 0 && slot < menu.serverSections.get(section).slotCount();

    }

    static void handleCreativeMenuDrag(StorageManagerGUIMenu menu, ServerPlayer player, List<Integer> dragSlots) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || !player.getAbilities().instabuild) return;
        Set<Integer> seen = new HashSet<>();
        for (int index : dragSlots) {
        if (seen.size() >= 256 || !seen.add(index) || index < 0 || index >= menu.slots.size()) continue;
        Slot slot = menu.slots.get(index);
        if (menu.isTerminalSlot(index) || !menu.canDragTo(slot) || !slot.mayPlace(carried)) continue;
        ItemStack existing = slot.getItem();
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, carried)) continue;
        int count = Math.min(carried.getCount(), TerminalInsertionRules.creativeCopyLimit(
        carried.getMaxStackSize(), slot.getMaxStackSize(carried)));
        if (count <= (existing.isEmpty() ? 0 : existing.getCount())) continue;
        slot.setByPlayer(carried.copyWithCount(count));
        slot.setChanged();
        }

    }

    static void clickRemote(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot, int button) {
        ItemStack carried = menu.getCarried();
        if (button != 2 && !carried.isEmpty() && menu.entity instanceof ServerPlayer player
        && menu.inventoryLockEnabled(player)) {
        UUID id = menu.terminalId();
        if (id != null) {
        List<TerminalOriginMemory.OriginRecord> matchingOrigins = MenuTransferLogic.matchingOriginRecords(menu, player, id, carried);
        if (!matchingOrigins.isEmpty()) {
        boolean sameOrigin = matchingOrigins.stream()
        .anyMatch(record -> menu.sameOriginConnection(adapter.connection(), record.connection()));
        if (sameOrigin) {
        int inserted = MenuTransferLogic.clickRemoteAtSlot(menu, adapter, slot, button);
        MenuTransferLogic.consumeOriginRecords(menu, player, id, matchingOrigins, inserted);
        return;
        }

        ItemStack itemType = carried.copyWithCount(1);
        ItemStack originInsert = button == 1 ? carried.copy() : carried;
        int returnedToOrigin = MenuInsertionLogic.insertIntoRememberedOrigins(menu, originInsert, button == 1 ? 1 : carried.getCount());
        if (button == 1 && returnedToOrigin > 0) {
        carried.shrink(returnedToOrigin);
        menu.setCarried(carried);
        return;
        }
        if (carried.isEmpty()) {
        menu.setCarried(carried);
        return;
        }
        int inserted = MenuTransferLogic.clickRemoteAtSlot(menu, adapter, slot, button);
        MenuTransferLogic.consumeMatchingOriginRecords(menu, player, id, itemType, inserted);
        return;
        }
        }
        }
        MenuTransferLogic.clickRemoteAtSlot(menu, adapter, slot, button);

    }

    static List<TerminalOriginMemory.OriginRecord> matchingOriginRecords(StorageManagerGUIMenu menu,
            ServerPlayer player, UUID id, ItemStack stack) {
        return TerminalOriginMemory.records(player, id).stream()
        .filter(record -> ItemStack.isSameItemSameComponents(record.item(), stack))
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

    static void consumeMatchingOriginRecords(StorageManagerGUIMenu menu, ServerPlayer player, UUID id, ItemStack stack, int count) {
        if (count <= 0 || stack.isEmpty()) return;
        MenuTransferLogic.consumeOriginRecords(menu, player, id, MenuTransferLogic.matchingOriginRecords(menu, player, id, stack), count);

    }

    static void discardOriginRecords(StorageManagerGUIMenu menu, ServerPlayer player, UUID id,
                                      List<TerminalOriginMemory.OriginRecord> records) {
        for (TerminalOriginMemory.OriginRecord record : records) {
        TerminalOriginMemory.discard(player, id, record.id());
        }

    }

    static int clickRemoteAtSlot(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot, int button) {
        InventoryAccess handler = adapter.handler();
        ItemStack carried = menu.getCarried();
        if (button == 2) {
        if (!menu.entity.getAbilities().instabuild) return 0;
        ItemStack existing = handler.getStackInSlot(slot);
        if (!existing.isEmpty()) menu.setCarried(existing.copyWithCount(existing.getMaxStackSize()));
        return 0;
        }
        if (!carried.isEmpty() && false) {
        // Sophisticated: sem API Fabric confirmada, mantém o clique genérico abaixo.
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, adapter.connection(), carried)) return 0;
        ItemStack existing = handler.getStackInSlot(slot);
        if (button == 0 && !existing.isEmpty()) {
        if (ItemStack.isSameItemSameComponents(existing, carried)) {
        // Same item: the real slot capacity decides. With room, insert and sum the
        // quantities; when the slot is full, end the operation without inserting or
        // swapping. Extraction keeps its own flow, which only runs with an empty cursor.
        if (Math.max(0, adapter.handler().getSlotLimit(slot) - (adapter.handler().getStackInSlot(slot).isEmpty() ? 0 : adapter.handler().getStackInSlot(slot).getCount())) > 0) {
        int requested = ManualInsertionRules.clickRequest(carried.getCount(), button == 1);
        int inserted = requested - adapter.handler().insertItem(slot, carried.copyWithCount(requested), false).getCount();
        menu.setCarried(carried);
        return Math.max(0, inserted);
        }
        return 0;
        }
        // Different item: swap only when the slot holds a single full stack or less.
        if (existing.getCount() <= existing.getMaxStackSize()) {
        return MenuTransferLogic.swapRemoteSlot(menu, adapter, slot, carried, button);
        }
        return 0;
        }
        int requested = ManualInsertionRules.clickRequest(carried.getCount(), button == 1);
        int inserted = requested - adapter.handler().insertItem(slot, carried.copyWithCount(requested), false).getCount();
        menu.setCarried(carried);
        return Math.max(0, inserted);
        }
        if (!carried.isEmpty() && MenuTransferLogic.supportsStorageDrawersManualClick(menu, adapter, slot)) {
        // Adaptação Fabric: clique manual usa a capacidade/inserção da gaveta física.
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, adapter.connection(), carried)) return 0;
        ItemStack existing = handler.getStackInSlot(slot);
        if (button == 0 && !existing.isEmpty()) {
        if (ItemStack.isSameItemSameComponents(existing, carried)) {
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
        return MenuTransferLogic.swapRemoteSlot(menu, adapter, slot, carried, button);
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
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, carried)) {
        return MenuTransferLogic.swapRemoteSlot(menu, adapter, slot, carried, button);
        }
        int requested = button == 1 ? 1 : carried.getCount();
        int inserted = MenuInsertionLogic.insertRemoteSlot(menu, handler, slot, carried, requested, adapter.connection());
        menu.setCarried(carried);
        return inserted;

    }

    static int swapRemoteSlot(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot, ItemStack carried, int button) {
        InventoryAccess handler = adapter.handler();
        ItemStack existing = handler.getStackInSlot(slot).copy();
        if (button == 1 && (carried.getCount() != 1 || existing.getCount() != 1)) return 0;
        if (button == 0 && false) {
        return MenuTransferLogic.swapSophisticatedRemoteSlot(menu, adapter, slot, handler, carried, existing);
        }
        if (!handler.isItemValid(slot, carried)
        || carried.getCount() > Math.min(handler.getSlotLimit(slot), carried.getMaxStackSize())
        || existing.getCount() > existing.getMaxStackSize()) return 0;
        ItemStack simulated = handler.extractItem(slot, existing.getCount(), true);
        if (!ItemStack.isSameItemSameComponents(existing, simulated)
        || simulated.getCount() != existing.getCount()) return 0;

        ItemStack extracted = MenuInsertionLogic.extractRemoteSlot(menu, handler, slot, existing.getCount(), adapter.connection());
        if (!ItemStack.isSameItemSameComponents(existing, extracted)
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

    static int swapSophisticatedRemoteSlot(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot, InventoryAccess handler,
                                            ItemStack carried, ItemStack existing) {
        // Unreachable without the Sophisticated Storage Fabric API; generic swap runs instead.
        return 0;
        /*
        if (carried.getCount() > Math.min(handler.getSlotLimit(slot), carried.getMaxStackSize())
        || existing.getCount() > existing.getMaxStackSize()) return 0;
        ItemStack simulated = handler.extractItem(slot, existing.getCount(), true);
        if (!ItemStack.isSameItemSameComponents(existing, simulated)
        || simulated.getCount() != existing.getCount()) return 0;

        ItemStack extracted = extractRemoteSlot(handler, slot, existing.getCount(), adapter.connection());
        if (!ItemStack.isSameItemSameComponents(existing, extracted)
        || extracted.getCount() != existing.getCount()) {
        if (!extracted.isEmpty()) {
        if (!true) {
        recordExtraction((ServerPlayer) entity, adapter.connection(), slot, extracted);
        ((ServerPlayer) entity).getInventory().placeItemBackInInventory(extracted);
        }
        }
        return 0;
        }

        ItemStack incoming = carried.copy();
        int inserted = SophisticatedStorageManualClicks.insert(
        world, adapter, slot, incoming, incoming.getCount());
        if (inserted == carried.getCount()) {
        recordExtraction((ServerPlayer) entity, adapter.connection(), slot, extracted);
        setCarried(extracted);
        return inserted;
        }

        if (true) return 0;

        ItemStack current = handler.getStackInSlot(slot);
        int cursorDebit = ItemStack.isSameItemSameComponents(current, carried)
        ? Math.min(carried.getCount(), current.getCount()) : 0;
        if (cursorDebit > 0) carried.shrink(cursorDebit);
        recordExtraction((ServerPlayer) entity, adapter.connection(), slot, extracted);
        ((ServerPlayer) entity).getInventory().placeItemBackInInventory(extracted);
        setCarried(carried);
        return cursorDebit;
        */

    }

    static boolean supportsSophisticatedManualClick(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot) {
        return false;

    }

    static boolean supportsStorageDrawersManualClick(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot) {
        return FabricLoader.getInstance().isModLoaded("storagedrawers")
        && StorageDrawersManualClicks.supports(menu.world, adapter, slot);

    }

    static int manualRemoteCapacity(StorageManagerGUIMenu menu, InventoryAdapter adapter, int slot, ItemStack carried) {
        if (false) {
        // Sophisticated: sem API Fabric confirmada.
        return Math.max(0, adapter.handler().getSlotLimit(slot) - (adapter.handler().getStackInSlot(slot).isEmpty() ? 0 : adapter.handler().getStackInSlot(slot).getCount()));
        }
        if (MenuTransferLogic.supportsStorageDrawersManualClick(menu, adapter, slot)) {
        return StorageDrawersManualClicks.simulatedCapacity(menu.world, adapter, slot, carried);
        }
        return 0;

    }

    static boolean isOriginLockedDragStartAllowed(StorageManagerGUIMenu menu, ServerPlayer player, ItemStack carried,
                                                   List<TerminalStorageClickPayload.SlotTarget> dragTargets) {
        if (carried.isEmpty() || dragTargets.isEmpty() || !menu.inventoryLockEnabled(player)) return true;
        List<TerminalOriginMemory.OriginRecord> origins = TerminalOriginMemory.records(player, menu.terminalId()).stream()
        .filter(record -> ItemStack.isSameItemSameComponents(record.item(), carried))
        .toList();
        if (origins.isEmpty()) return true;
        TerminalConnection startConnection = MenuTransferLogic.dragStartConnection(menu, dragTargets.get(0));
        boolean startInOrigin = startConnection != null && origins.stream()
        .anyMatch(record -> menu.sameOriginConnection(startConnection, record.connection()));
        return ManualInsertionRules.isOriginDragStartAllowed(true, !origins.isEmpty(), startInOrigin);

    }

    static TerminalConnection dragStartConnection(StorageManagerGUIMenu menu,
            TerminalStorageClickPayload.SlotTarget target) {
        if (target.section() < 0 || target.section() >= menu.serverSections.size()) return null;
        ServerSection section = menu.serverSections.get(target.section());
        if (target.slot() < 0 || target.slot() >= section.slotCount()) return null;
        TerminalConnection connection = section.connection();
        if (!section.searchResults().isEmpty()) {
        SearchEntry entry = section.searchResults().get(target.slot());
        connection = entry.connection();
        }
        return connection;

    }

    static void handleRemoteDrag(StorageManagerGUIMenu menu, ServerPlayer player, TerminalStorageClickPayload click) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) return;
        boolean creativeFill = click.button() == 2;
        if (creativeFill && !player.getAbilities().instabuild) return;
        if (!creativeFill && !click.shift()
        && !MenuTransferLogic.isOriginLockedDragStartAllowed(menu, player, carried, click.dragTargets())) {
        return;
        }
        int requested = click.button() == 1
        ? Math.min(carried.getCount(), click.dragTargets().size()) : carried.getCount();
        ItemStack itemType = carried.copyWithCount(1);

        List<RemoteDestination> destinations = new ArrayList<>();
        List<ManualRemoteDestination> manualDestinations = new ArrayList<>();
        Set<TerminalStorageClickPayload.SlotTarget> seen = new HashSet<>();
        boolean targetsOrigin = false;
        boolean hasDirectManualDestination = false;
        List<TerminalOriginMemory.OriginRecord> matchingOrigins = menu.inventoryLockEnabled(player)
        ? MenuTransferLogic.matchingOriginRecords(menu, player, menu.terminalId(), carried) : List.of();
        for (TerminalStorageClickPayload.SlotTarget target : click.dragTargets()) {
        if (destinations.size() >= 256 || !seen.add(target)
        || target.section() < 0 || target.section() >= menu.serverSections.size()) continue;
        ServerSection section = menu.serverSections.get(target.section());
        if (target.slot() < 0 || target.slot() >= section.slotCount()) continue;

        TerminalConnection connection = section.connection();
        int handlerSlot = target.slot();
        if (!section.searchResults().isEmpty()) {
        SearchEntry entry = section.searchResults().get(target.slot());
        connection = entry.connection();
        handlerSlot = entry.slot();
        }
        if (connection == null) continue;
        InventoryAdapter.Resolution resolution = MenuConnectionLogic.verifyConnection(menu, connection, true);
        InventoryAdapter adapter = resolution.adapter();
        if (resolution.status() != ConnectionStatus.AVAILABLE || adapter == null
        || handlerSlot < 0 || handlerSlot >= adapter.getSlots()) continue;
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, connection, carried)) continue;
        boolean directManual = MenuTransferLogic.supportsSophisticatedManualClick(menu, adapter, handlerSlot)
        || MenuTransferLogic.supportsStorageDrawersManualClick(menu, adapter, handlerSlot);
        int capacity = directManual
        ? MenuTransferLogic.manualRemoteCapacity(menu, adapter, handlerSlot, carried)
        : MenuInsertionLogic.canAcceptRemoteSlot(menu, adapter.handler(), handlerSlot, carried) ? carried.getCount() : 0;
        if (capacity <= 0) continue;
        TerminalConnection targetConnection = connection;
        if (matchingOrigins.stream()
        .anyMatch(record -> menu.sameOriginConnection(targetConnection, record.connection()))) {
        targetsOrigin = true;
        }
        destinations.add(new RemoteDestination(adapter.handler(), handlerSlot, connection));
        manualDestinations.add(new ManualRemoteDestination(adapter, handlerSlot, directManual, capacity));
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
        for (ManualRemoteDestination destination : manualDestinations) {
        MenuTransferLogic.fillRemoteSlotCreative(menu, destination, carried);
        }
        } else {
        int distributionBudget = Math.max(0, requested - originInserted);
        int remoteInserted = 0;
        List<Integer> capacities = new ArrayList<>(manualDestinations.size());
        for (ManualRemoteDestination destination : manualDestinations) {
        capacities.add(destination.directManual()
        ? destination.capacity() : distributionBudget);
        }
        ManualInsertionRules.DragPlan plan = ManualInsertionRules.planDrag(
        distributionBudget, capacities, click.button() == 1);
        if (click.button() == 1) {
        for (int i = 0; i < destinations.size(); i++) {
        if (distributionBudget <= 0 || carried.isEmpty()) break;
        ManualRemoteDestination destination = manualDestinations.get(i);
        int amount = plan.insertions().get(i);
        if (amount <= 0) continue;
        int inserted = hasDirectManualDestination
        ? MenuTransferLogic.insertManualRemoteSlot(menu, destination, carried, amount)
        : MenuInsertionLogic.insertRemoteSlot(menu, destinations.get(i).handler(), destination.slot(), carried, amount, null);
        distributionBudget -= inserted;
        remoteInserted += inserted;
        }
        } else {
        for (int i = 0; i < destinations.size(); i++) {
        if (carried.isEmpty() || distributionBudget <= 0) break;
        ManualRemoteDestination destination = manualDestinations.get(i);
        int amount = plan.insertions().get(i);
        if (amount <= 0) continue;
        int requestedAmount = Math.min(amount, distributionBudget);
        int inserted = hasDirectManualDestination
        ? MenuTransferLogic.insertManualRemoteSlot(menu, destination, carried, requestedAmount)
        : MenuInsertionLogic.insertRemoteSlot(menu, destinations.get(i).handler(), destination.slot(), carried, requestedAmount, null);
        distributionBudget -= inserted;
        remoteInserted += inserted;
        }
        }
        if (remoteInserted > 0) {
        MenuTransferLogic.consumeMatchingOriginRecords(menu, player, menu.terminalId(), itemType, remoteInserted);
        }
        }
        menu.setCarried(carried);

    }

    static int insertManualRemoteSlot(StorageManagerGUIMenu menu, ManualRemoteDestination destination, ItemStack carried, int requested) {
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, destination.adapter().connection(), carried)) return 0;
        if (false) {
        // Sophisticated: sem API Fabric confirmada.
        return 0;
        }
        if (MenuTransferLogic.supportsStorageDrawersManualClick(menu, destination.adapter(), destination.slot())) {
        return Math.max(0, StorageDrawersManualClicks.insert(
        menu.world, destination.adapter(), destination.slot(), carried, requested));
        }
        return MenuInsertionLogic.insertRemoteSlot(menu, destination.adapter().handler(), destination.slot(), carried, requested, destination.adapter().connection());

    }

    static void handleRemoteShiftDrag(StorageManagerGUIMenu menu, ServerPlayer player, TerminalStorageClickPayload click) {
        Set<TerminalStorageClickPayload.SlotTarget> seen = new HashSet<>();
        for (TerminalStorageClickPayload.SlotTarget target : click.dragTargets()) {
        if (seen.size() >= 256 || !seen.add(target)
        || target.section() < 0 || target.section() >= menu.serverSections.size()) continue;
        ServerSection section = menu.serverSections.get(target.section());
        if (target.slot() < 0 || target.slot() >= section.slotCount()) continue;
        TerminalConnection connection = section.connection();
        int handlerSlot = target.slot();
        if (!section.searchResults().isEmpty()) {
        SearchEntry entry = section.searchResults().get(target.slot());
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

    static void fillRemoteSlotCreative(StorageManagerGUIMenu menu, ManualRemoteDestination destination, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!MenuInsertionLogic.filterAllowsInsertion(menu, destination.adapter().connection(), stack)) return;
        InventoryAccess handler = destination.adapter().handler();
        int slot = destination.slot();
        ItemStack existing = handler.getStackInSlot(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack)) return;
        int limit = TerminalInsertionRules.creativeCopyLimit(
        stack.getMaxStackSize(), handler.getSlotLimit(slot));
        int capacity = Math.max(0, limit - (existing.isEmpty() ? 0 : existing.getCount()));
        if (capacity <= 0) return;
        ItemStack offered = stack.copyWithCount(capacity);
        if (MenuTransferLogic.supportsStorageDrawersManualClick(menu, destination.adapter(), slot)) {
        StorageDrawersManualClicks.insert(menu.world, destination.adapter(), slot, offered, capacity);
        } else {
        MenuInsertionLogic.insertRemoteSlot(menu, handler, slot, offered, capacity, destination.adapter().connection());
        }

    }

}
