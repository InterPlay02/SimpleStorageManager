package net.interplay.simplestoragemanager.client.gui;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.InputConstants;
import org.joml.Vector2i;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalClearCraftingPayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalLockTogglePayload;
import net.interplay.simplestoragemanager.network.TerminalOrganizePayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.TerminalScaleChoice;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.logic.TerminalTitleLogic;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen} (NeoForge 1.21.11 port). */
final class ScreenDragPreview {
    private ScreenDragPreview() { }

    static boolean isManualDragStartAllowed(StorageManagerGUIScreen screen, ItemStack carried, boolean startInOriginInventory, boolean startInPlayerInventory) {
if (carried.isEmpty() || !screen.view.locked()) return true;
        boolean carriedHasOrigin = false;
        for (TerminalViewPayload.OriginTarget origin : screen.view.originTargets()) {
            if (ItemStack.isSameItemSameComponents(origin.item(), carried)) {
                carriedHasOrigin = true;
                break;
            }
        }
        if (!carriedHasOrigin) return true;
        return ManualInsertionRules.isManualDragStartAllowed(screen.view.locked(), carriedHasOrigin, startInOriginInventory, startInPlayerInventory);
    }

    static boolean isPlayerInventoryDragStartSlot(StorageManagerGUIScreen screen, int slotIndex) {
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
return slotIndex >= menu.mainInventoryStart && slotIndex < menu.hotbarStart + 9;
    }

    static boolean isCraftingDragStartSlot(StorageManagerGUIScreen screen, int slotIndex) {
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
return slotIndex >= menu.craftingGridStart && slotIndex < menu.craftingGridStart + 9;
    }

    static boolean isRemoteDragStartInOrigin(StorageManagerGUIScreen screen, RemoteHit hit) {
        final Long2ObjectOpenHashMap<UUID> remoteConnectionIds = screen.remoteConnectionIds;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || !screen.view.locked()) return true;
        List<TerminalViewPayload.OriginTarget> origins = screen.view.originTargets();
        boolean carriedHasOrigin = false;
        for (TerminalViewPayload.OriginTarget origin : origins) {
            if (ItemStack.isSameItemSameComponents(origin.item(), carried)) {
                carriedHasOrigin = true;
                break;
            }
        }
        if (!carriedHasOrigin) return true;
        UUID hitConnectionId = remoteConnectionIds.get(screen.key(hit.section(), hit.slot()));
        UUID originConnectionId = null;
        for (TerminalViewPayload.OriginTarget origin : origins) {
            if (!ItemStack.isSameItemSameComponents(origin.item(), carried)) continue;
            UUID candidate = remoteConnectionIds.get(screen.key(origin.section(), origin.slot()));
            if (candidate != null) {
                originConnectionId = candidate;
                break;
            }
        }
        return originConnectionId != null && hitConnectionId != null && hitConnectionId.equals(originConnectionId);
    }

    static void clearItemDragState(StorageManagerGUIScreen screen) {
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        int remoteDragMode = screen.remoteDragMode;
        boolean remoteDragShift = screen.remoteDragShift;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
    }

    static void beginRemoteDrag(StorageManagerGUIScreen screen, RemoteHit hit, int button, boolean shift, boolean creative) {
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        int remoteDragMode = screen.remoteDragMode;
        boolean remoteDragShift = screen.remoteDragShift;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
screen.itemDragButton = button;
        screen.itemDragShift = shift;
        screen.itemDragCreative = creative;
        screen.itemDragMoved = false;
        screen.itemDragStartSlot = -1;
        itemDragSlots.clear();
        screen.remoteDragMode = creative ? 2 : button == 1 ? 1 : 0;
        screen.remoteDragShift = shift;
        screen.remoteDragInitialCarried = menu.getCarried().copy();
        remoteDragTargets.clear();
        addRemoteDragTarget(screen, hit);
        updateCombinedPreview(screen);
    }

    static void beginStaticDrag(StorageManagerGUIScreen screen, Slot slot, int button, boolean shift, boolean creative) {
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        int remoteDragMode = screen.remoteDragMode;
        boolean remoteDragShift = screen.remoteDragShift;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
screen.itemDragButton = button;
        screen.itemDragShift = shift;
        screen.itemDragCreative = creative;
        screen.itemDragMoved = false;
        screen.itemDragStartSlot = slot.index;
        itemDragSlots.clear();
        itemDragSlots.add(slot.index);
        screen.remoteDragMode = creative ? 2 : button == 1 ? 1 : 0;
        screen.remoteDragShift = shift;
        screen.remoteDragInitialCarried = menu.getCarried().copy();
        remoteDragTargets.clear();
        updateCombinedPreview(screen);
    }

    static void addStaticDragTarget(StorageManagerGUIScreen screen, Slot slot) {
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
if (itemDragShift && itemDragStartSlot < 0) return;
        if (slot == null || itemDragSlots.size() >= 256 || !itemDragSlots.add(slot.index)) return;
        if (itemDragSlots.size() > 1 || !remoteDragTargets.isEmpty()) screen.itemDragMoved = true;
        updateCombinedPreview(screen);
        finishDragWhenCarriedIsEmpty(screen);
    }

    static void updateCombinedPreview(StorageManagerGUIScreen screen) {
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        ItemStack remotePreviewCarried = screen.remotePreviewCarried;
if (!itemDragSlots.isEmpty()) updateStaticPreview(screen);
        else screen.remotePreviewCarried = remoteDragInitialCarried.copy();
        if (!remoteDragTargets.isEmpty()) updateRemotePreview(screen);
    }

    static void updateStaticPreview(StorageManagerGUIScreen screen) {
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        final Player player = screen.player;
        final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = screen.playerPreviewItems;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        ItemStack remotePreviewCarried = screen.remotePreviewCarried;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
playerPreviewItems.clear();
        ItemStack remaining = menu.getCarried().copy();
        if (itemDragShift || remaining.isEmpty()) {
            if (itemDragShift) updateShiftPreview(screen);
            screen.remotePreviewCarried = remaining;
            return;
        }
        Int2ObjectOpenHashMap<ItemStack> working = new Int2ObjectOpenHashMap<>();
        List<Integer> eligible = new ArrayList<>();
        for (int index : itemDragSlots) {
            Slot slot = menu.slots.get(index);
            ItemStack existing = slot.getItem().copy();
            if (!menu.canDragTo(slot) || !slot.mayPlace(remaining)
                    || !existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, remaining)) continue;
            if (!itemDragCreative && remaining.getCount() <= eligible.size()) continue;
            int limit = Math.min(remaining.getMaxStackSize(), slot.getMaxStackSize(remaining));
            if (limit > (existing.isEmpty() ? 0 : existing.getCount())) {
                eligible.add(index);
                working.put(index, existing);
            }
        }
        if (itemDragCreative) {
            if (player.getAbilities().instabuild) {
                for (int index : eligible) {
                    Slot slot = menu.slots.get(index);
                    int count = Math.min(remaining.getCount(), slot.getMaxStackSize(remaining));
                    ItemStack existing = working.get(index);
                    working.put(index, existing.isEmpty() ? remaining.copyWithCount(count)
                            : existing.copyWithCount(Math.max(existing.getCount(), count)));
                }
            }
        } else {
            int amount = itemDragButton == 1 ? 1 : eligible.isEmpty() ? 0 : remaining.getCount() / eligible.size();
            for (int index : eligible) {
                if (remaining.isEmpty() || amount <= 0) break;
                Slot slot = menu.slots.get(index);
                ItemStack existing = working.get(index);
                int currentCount = existing.isEmpty() ? 0 : existing.getCount();
                int limit = Math.min(remaining.getMaxStackSize(), slot.getMaxStackSize(remaining));
                int inserted = Math.min(amount, limit - currentCount);
                if (inserted <= 0) continue;
                working.put(index, existing.isEmpty() ? remaining.copyWithCount(inserted)
                        : existing.copyWithCount(currentCount + inserted));
                remaining.shrink(inserted);
            }
        }
        playerPreviewItems.putAll(working);
        screen.remotePreviewCarried = itemDragCreative ? remoteDragInitialCarried.copy() : remaining;
        publishVisualPreview(screen);
    }

    static void updateShiftPreview(StorageManagerGUIScreen screen) {
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        long latestShiftPreviewRequestId = screen.latestShiftPreviewRequestId;
        long nextShiftPreviewRequestId = screen.nextShiftPreviewRequestId;
        final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = screen.playerPreviewItems;
        final Long2ObjectOpenHashMap<ItemStack> remotePreviewItems = screen.remotePreviewItems;
if (isUpgradeExtractionShiftDrag(screen)) {
            playerPreviewItems.clear();
            remotePreviewItems.clear();
            updateUpgradeExtractionPreview(screen);
            publishVisualPreview(screen);
        }
        screen.latestShiftPreviewRequestId = ++nextShiftPreviewRequestId;
        ClientPacketDistributor.sendToServer(new TerminalShiftDragPreviewRequestPayload(
                latestShiftPreviewRequestId, List.copyOf(itemDragSlots)));
    }

    static boolean isUpgradeExtractionShiftDrag(StorageManagerGUIScreen screen) {
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
return itemDragShift && itemDragStartSlot >= menu.upgradeStart
                && itemDragStartSlot < menu.upgradeStart + 3
                && !itemDragSlots.isEmpty()
                && itemDragSlots.stream().allMatch(index ->
                index >= menu.upgradeStart && index < menu.upgradeStart + 3);
    }

    static void updateUpgradeExtractionPreview(StorageManagerGUIScreen screen) {
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = screen.playerPreviewItems;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
boolean hasLevel2 = !menu.slots.get(menu.upgradeStart + UpgradeSlotRules.MIDDLE_SLOT)
                .getItem().isEmpty();
        boolean hasLevel3 = !menu.slots.get(menu.upgradeStart + UpgradeSlotRules.TOP_SLOT)
                .getItem().isEmpty();
        Int2ObjectOpenHashMap<ItemStack> playerStacks = new Int2ObjectOpenHashMap<>();
        Int2ObjectOpenHashMap<ItemStack> originalPlayerStacks = new Int2ObjectOpenHashMap<>();
        for (int index = menu.mainInventoryStart; index < menu.hotbarStart + 9; index++) {
            if (menu.isTerminalSlot(index)) continue;
            ItemStack stack = menu.slots.get(index).getItem().copy();
            playerStacks.put(index, stack);
            originalPlayerStacks.put(index, stack.copy());
        }

        for (int sourceIndex : itemDragSlots) {
            int upgradeSlot = sourceIndex - menu.upgradeStart;
            if (!UpgradeSlotRules.canRemove(upgradeSlot, hasLevel2, hasLevel3)) continue;
            ItemStack source = menu.slots.get(sourceIndex).getItem().copy();
            if (source.isEmpty()) continue;
            ItemStack moving = source.copy();
            for (int pass = 0; pass < 2 && !moving.isEmpty(); pass++) {
                for (int targetIndex = menu.mainInventoryStart;
                     targetIndex < menu.hotbarStart + 9 && !moving.isEmpty(); targetIndex++) {
                    Slot target = menu.slots.get(targetIndex);
                    if (menu.isTerminalSlot(targetIndex) || !target.mayPlace(moving)) continue;
                    ItemStack existing = playerStacks.get(targetIndex);
                    if (pass == 0 && (existing.isEmpty()
                            || !ItemStack.isSameItemSameComponents(existing, moving))) continue;
                    if (pass == 1 && !existing.isEmpty()) continue;
                    int currentCount = existing.isEmpty() ? 0 : existing.getCount();
                    int limit = Math.min(moving.getMaxStackSize(), target.getMaxStackSize(moving));
                    int accepted = Math.min(moving.getCount(), Math.max(0, limit - currentCount));
                    if (accepted <= 0) continue;
                    playerStacks.put(targetIndex, existing.isEmpty()
                            ? moving.copyWithCount(accepted)
                            : existing.copyWithCount(currentCount + accepted));
                    moving.shrink(accepted);
                }
            }
            if (moving.getCount() != source.getCount()) {
                playerPreviewItems.put(sourceIndex, moving);
            }
            if (moving.isEmpty()) {
                if (upgradeSlot == UpgradeSlotRules.TOP_SLOT) hasLevel3 = false;
                if (upgradeSlot == UpgradeSlotRules.MIDDLE_SLOT) hasLevel2 = false;
            }
        }
        for (Map.Entry<Integer, ItemStack> entry : playerStacks.entrySet()) {
            if (!ItemStack.matches(originalPlayerStacks.get(entry.getKey()), entry.getValue())) {
                playerPreviewItems.put(entry.getKey(), entry.getValue());
            }
        }
    }

    static void applyShiftDragPreview(StorageManagerGUIScreen screen, TerminalShiftDragPreviewPayload payload) {
        long appliedShiftPreviewRequestId = screen.appliedShiftPreviewRequestId;
        boolean itemDragShift = screen.itemDragShift;
        long latestShiftPreviewRequestId = screen.latestShiftPreviewRequestId;
        final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = screen.playerPreviewItems;
        final Long2ObjectOpenHashMap<UUID> remoteConnectionIds = screen.remoteConnectionIds;
        final Long2ObjectOpenHashMap<ItemStack> remotePreviewItems = screen.remotePreviewItems;
        boolean shiftDragCommitPending = screen.shiftDragCommitPending;
        final Int2ObjectOpenHashMap<ItemStack> visualPlayerPreviewItems = screen.visualPlayerPreviewItems;
        ItemStack visualRemotePreviewCarried = screen.visualRemotePreviewCarried;
        final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems = screen.visualRemotePreviewItems;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
        if ((!itemDragShift && !shiftDragCommitPending)
                || payload.requestId() != latestShiftPreviewRequestId) {
            return;
        }
        screen.appliedShiftPreviewRequestId = payload.requestId();
        // While a shift-drag is still being planned or applied, an incomplete response must not wipe
        // the current preview: the drag keeps moving and the display has to hold a consistent state
        // until the plan for the current drag is known.
        boolean applies = payload.complete() || !(itemDragShift || shiftDragCommitPending);
        if (applies) {
            playerPreviewItems.clear();
            remotePreviewItems.clear();
            visualPlayerPreviewItems.clear();
            visualRemotePreviewItems.clear();
            screen.visualRemotePreviewCarried = null;
        }
        if (payload.complete()) {
            for (TerminalShiftDragPreviewPayload.RemoteResult destination : payload.destinations()) {
                long slotKey = screen.key(destination.section(), destination.slot());
                if (!destination.connectionId().equals(remoteConnectionIds.get(slotKey))
                        || destination.storageSlot() != screen.remoteStorageSlots.getOrDefault(slotKey, -1)) {
                    cancelPendingShiftDrag(screen);
                    screen.requestView(screen.view.scrollOffset());
                    return;
                }
            }
            for (TerminalShiftDragPreviewPayload.SourceResult source : payload.sources()) {
                if (source.menuSlot() >= 0 && source.menuSlot() < menu.slots.size()) {
                    playerPreviewItems.put(source.menuSlot(), source.remaining());
                }
            }
            for (TerminalShiftDragPreviewPayload.PlayerResult destination : payload.playerDestinations()) {
                if (destination.menuSlot() >= 0 && destination.menuSlot() < menu.slots.size()) {
                    playerPreviewItems.put(destination.menuSlot(), destination.stack());
                }
            }
            for (TerminalShiftDragPreviewPayload.RemoteResult destination : payload.destinations()) {
                remotePreviewItems.put(screen.key(destination.section(), destination.slot()), destination.stack());
            }
            publishVisualPreview(screen);
        }
        if (shiftDragCommitPending) {
            sendShiftDragCommit(screen);
        }
    }

    static void finishItemDrag(StorageManagerGUIScreen screen) {
        long appliedShiftPreviewRequestId = screen.appliedShiftPreviewRequestId;
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        long latestShiftPreviewRequestId = screen.latestShiftPreviewRequestId;
        long nextOperationSequence = screen.nextOperationSequence;
        long pendingOperationSequence = screen.pendingOperationSequence;
        final Player player = screen.player;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        int remoteDragMode = screen.remoteDragMode;
        boolean remoteDragShift = screen.remoteDragShift;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        boolean shiftDragCommitPending = screen.shiftDragCommitPending;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
        net.minecraft.client.Minecraft minecraft = screen.mc();
boolean shiftOperation = itemDragShift
                && (!itemDragSlots.isEmpty() || !remoteDragTargets.isEmpty());
        if (shiftOperation && pendingOperationSequence == 0) {
            screen.nextOperationSequence = screen.nextOperationSequence + 1;
            screen.pendingOperationSequence = screen.nextOperationSequence;
        }
        if (shiftOperation && !(isUpgradeExtractionShiftDrag(screen) && itemDragMoved) && !itemDragSlots.isEmpty()
                && appliedShiftPreviewRequestId != latestShiftPreviewRequestId) {
            screen.shiftDragCommitPending = true;
            screen.itemDragButton = -1;
            return;
        }
        if (!itemDragSlots.isEmpty() && itemDragShift) {
            sendShiftDragCommit(screen);
        } else if (!itemDragSlots.isEmpty() && !itemDragCreative && itemDragMoved) {
            int type = remoteDragMode;
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId, -999,
                    net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(0, type),
                    net.minecraft.world.inventory.ClickType.QUICK_CRAFT, player);
            for (int slotIndex : itemDragSlots) {
                minecraft.gameMode.handleInventoryMouseClick(menu.containerId, slotIndex,
                        net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(1, type),
                        net.minecraft.world.inventory.ClickType.QUICK_CRAFT, player);
            }
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId, -999,
                    net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(2, type),
                    net.minecraft.world.inventory.ClickType.QUICK_CRAFT, player);
        } else if (!itemDragSlots.isEmpty() && !itemDragMoved && itemDragStartSlot >= 0) {
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId, itemDragStartSlot,
                    itemDragCreative ? itemDragButton : itemDragButton == 1 ? 1 : 0,
                    itemDragShift ? net.minecraft.world.inventory.ClickType.QUICK_MOVE
                            : itemDragCreative ? net.minecraft.world.inventory.ClickType.CLONE
                            : net.minecraft.world.inventory.ClickType.PICKUP,
                    player);
        }
        boolean hasRemoteTargets = !remoteDragTargets.isEmpty();
        if (itemDragCreative && (hasRemoteTargets || !itemDragSlots.isEmpty())) {
            if (itemDragMoved) {
                TerminalStorageClickPayload.SlotTarget first = hasRemoteTargets
                        ? remoteDragTargets.get(0) : new TerminalStorageClickPayload.SlotTarget(-1, -1);
                ClientPacketDistributor.sendToServer(new TerminalStorageClickPayload(first.section(), first.slot(), 2,
                        false, List.copyOf(remoteDragTargets), List.copyOf(itemDragSlots)));
            } else if (hasRemoteTargets) {
                TerminalStorageClickPayload.SlotTarget target = remoteDragTargets.get(0);
                ClientPacketDistributor.sendToServer(new TerminalStorageClickPayload(
                        target.section(), target.slot(), 2, false));
            }
        } else if (hasRemoteTargets) {
            TerminalStorageClickPayload.SlotTarget first = remoteDragTargets.get(0);
            boolean sendBatch = itemDragMoved || remoteDragShift;
            ClientPacketDistributor.sendToServer(sendBatch
                    ? new TerminalStorageClickPayload(first.section(), first.slot(), remoteDragMode,
                            remoteDragShift, List.copyOf(remoteDragTargets), List.of(),
                            remoteDragShift ? pendingOperationSequence : 0)
                    : new TerminalStorageClickPayload(first.section(), first.slot(), remoteDragMode, false));
        }
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
        if (!hasRemoteTargets && !shiftOperation) clearRemotePreview(screen);
    }

    static void sendShiftDragCommit(StorageManagerGUIScreen screen) {
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        long latestShiftPreviewRequestId = screen.latestShiftPreviewRequestId;
        long pendingOperationSequence = screen.pendingOperationSequence;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        int remoteDragMode = screen.remoteDragMode;
        boolean remoteDragShift = screen.remoteDragShift;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        boolean shiftDragCommitPending = screen.shiftDragCommitPending;
ClientPacketDistributor.sendToServer(new TerminalStorageClickPayload(-1, -1, 0, true,
                List.of(), List.copyOf(itemDragSlots), pendingOperationSequence,
                isUpgradeExtractionShiftDrag(screen) && itemDragMoved ? 0 : latestShiftPreviewRequestId));
        screen.shiftDragCommitPending = false;
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
    }

    static void cancelPendingShiftDrag(StorageManagerGUIScreen screen) {
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        long pendingOperationSequence = screen.pendingOperationSequence;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        int remoteDragMode = screen.remoteDragMode;
        boolean remoteDragShift = screen.remoteDragShift;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        boolean shiftDragCommitPending = screen.shiftDragCommitPending;
screen.shiftDragCommitPending = false;
        screen.pendingOperationSequence = 0;
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
        clearRemotePreview(screen);
    }

    static void addRemoteDragTarget(StorageManagerGUIScreen screen, RemoteHit hit) {
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        int itemDragStartSlot = screen.itemDragStartSlot;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
if (itemDragShift && itemDragStartSlot >= 0) return;
        if (hit == null || remoteDragTargets.size() >= 256) return;
        TerminalStorageClickPayload.SlotTarget target =
                new TerminalStorageClickPayload.SlotTarget(hit.section(), hit.slot());
        if (!remoteDragTargets.contains(target)) {
            if (!remoteDragTargets.isEmpty() || !itemDragSlots.isEmpty()) screen.itemDragMoved = true;
            remoteDragTargets.add(target);
            updateCombinedPreview(screen);
            finishDragWhenCarriedIsEmpty(screen);
        }
    }

    static void finishDragWhenCarriedIsEmpty(StorageManagerGUIScreen screen) {
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        ItemStack remotePreviewCarried = screen.remotePreviewCarried;
if (!itemDragMoved || itemDragShift || itemDragCreative
                || remotePreviewCarried == null || !remotePreviewCarried.isEmpty()) return;
        if (itemDragButton == 1 || itemDragButton == 0
                && eligibleDragSlotCount(screen) >= remoteDragInitialCarried.getCount()) finishItemDrag(screen);
    }

    static int eligibleDragSlotCount(StorageManagerGUIScreen screen) {
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        final Long2ObjectOpenHashMap<ItemStack> remoteItems = screen.remoteItems;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
int eligible = 0;
        ItemStack carried = remoteDragInitialCarried;
        for (int index : itemDragSlots) {
            Slot slot = menu.slots.get(index);
            ItemStack existing = slot.getItem();
            if (menu.canDragTo(slot) && slot.mayPlace(carried)
                    && (existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, carried))
                    && slot.getMaxStackSize(carried) > (existing.isEmpty() ? 0 : existing.getCount())) {
                eligible++;
            }
        }
        for (TerminalStorageClickPayload.SlotTarget target : remoteDragTargets) {
            long slotKey = screen.key(target.section(), target.slot());
            ItemStack existing = remoteItems.getOrDefault(slotKey, ItemStack.EMPTY);
            if ((existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, carried))
                    && screen.remoteSlotLimit(slotKey, carried) > (existing.isEmpty() ? 0 : existing.getCount())) {
                eligible++;
            }
        }
        return eligible;
    }

    static void updateRemotePreview(StorageManagerGUIScreen screen) {
        final Set<Integer> itemDragSlots = screen.itemDragSlots;
        final Player player = screen.player;
        final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = screen.playerPreviewItems;
        ItemStack remoteDragInitialCarried = screen.remoteDragInitialCarried;
        int remoteDragMode = screen.remoteDragMode;
        boolean remoteDragShift = screen.remoteDragShift;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        final Long2ObjectOpenHashMap<ItemStack> remoteItems = screen.remoteItems;
        ItemStack remotePreviewCarried = screen.remotePreviewCarried;
        final Long2ObjectOpenHashMap<ItemStack> remotePreviewItems = screen.remotePreviewItems;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
remotePreviewItems.clear();
        ItemStack remaining = itemDragSlots.isEmpty()
                ? remoteDragInitialCarried.copy()
                : remotePreviewCarried == null ? remoteDragInitialCarried.copy() : remotePreviewCarried.copy();
        if (remoteDragShift) {
            playerPreviewItems.clear();
            for (int index = menu.mainInventoryStart; index < menu.hotbarStart + 9; index++) {
                playerPreviewItems.put(index, menu.slots.get(index).getItem().copy());
            }
            for (TerminalStorageClickPayload.SlotTarget target : remoteDragTargets) {
                long slotKey = screen.key(target.section(), target.slot());
                ItemStack source = remoteItems.getOrDefault(slotKey, ItemStack.EMPTY).copy();
                if (source.isEmpty()) continue;
                int requested = TerminalInsertionRules.shiftExtractionCount(source.getCount(),
                        source.getMaxStackSize());
                ItemStack moving = source.copyWithCount(requested);
                insertPreviewIntoPlayerInventory(screen, moving);
                source.shrink(requested - moving.getCount());
                remotePreviewItems.put(slotKey, source);
            }
            screen.remotePreviewCarried = ItemStack.EMPTY;
            publishVisualPreview(screen);
            return;
        }
        List<TerminalStorageClickPayload.SlotTarget> eligible = new ArrayList<>();
        Long2ObjectOpenHashMap<ItemStack> working = new Long2ObjectOpenHashMap<>();
        for (TerminalStorageClickPayload.SlotTarget target : remoteDragTargets) {
            long slotKey = screen.key(target.section(), target.slot());
            ItemStack existing = remoteItems.getOrDefault(slotKey, ItemStack.EMPTY).copy();
            if (!existing.isEmpty() && (remaining.isEmpty()
                    || !ItemStack.isSameItemSameComponents(existing, remaining))) continue;
            if (!remaining.isEmpty() && existing.getCount() >= screen.remoteSlotLimit(slotKey, remaining)) continue;
            eligible.add(target);
            working.put(slotKey, existing);
        }

        if (remaining.isEmpty()) return;
        if (remoteDragMode == 2 && player.getAbilities().instabuild) {
            for (TerminalStorageClickPayload.SlotTarget target : eligible) {
                long slotKey = screen.key(target.section(), target.slot());
                ItemStack existing = working.get(slotKey);
                int limit = screen.remoteSlotLimit(slotKey, remaining);
                int count = Math.min(remaining.getCount(), limit);
                if (count <= 0) continue;
                if (existing.isEmpty()) {
                    working.put(slotKey, remaining.copyWithCount(count));
                } else {
                    working.put(slotKey, existing.copyWithCount(Math.max(existing.getCount(), count)));
                }
            }
        } else {
            int amount = remoteDragMode == 1 ? 1 : eligible.isEmpty() ? 0 : remaining.getCount() / eligible.size();
            for (TerminalStorageClickPayload.SlotTarget target : eligible) {
                if (remaining.isEmpty() || amount <= 0) break;
                long slotKey = screen.key(target.section(), target.slot());
                ItemStack existing = working.get(slotKey);
                int currentCount = existing.isEmpty() ? 0 : existing.getCount();
                int inserted = Math.min(amount, screen.remoteSlotLimit(slotKey, remaining) - currentCount);
                if (inserted <= 0) continue;
                working.put(slotKey, existing.isEmpty() ? remaining.copyWithCount(inserted)
                        : existing.copyWithCount(currentCount + inserted));
                remaining.shrink(inserted);
            }
        }
        remotePreviewItems.putAll(working);
        screen.remotePreviewCarried = remoteDragMode == 2 ? remoteDragInitialCarried.copy() : remaining;
        publishVisualPreview(screen);
    }

    static void insertPreviewIntoPlayerInventory(StorageManagerGUIScreen screen, ItemStack moving) {
        final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = screen.playerPreviewItems;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
for (int pass = 0; pass < 2 && !moving.isEmpty(); pass++) {
            for (int index = menu.mainInventoryStart; index < menu.hotbarStart + 9 && !moving.isEmpty(); index++) {
                Slot slot = menu.slots.get(index);
                if (menu.isTerminalSlot(index) || !slot.mayPlace(moving)) continue;
                ItemStack current = playerPreviewItems.get(index);
                if (pass == 0 && (current.isEmpty() || !ItemStack.isSameItemSameComponents(current, moving))) continue;
                if (pass == 1 && !current.isEmpty()) continue;
                int limit = Math.min(moving.getMaxStackSize(), slot.getMaxStackSize(moving));
                int available = limit - (current.isEmpty() ? 0 : current.getCount());
                int count = Math.min(moving.getCount(), available);
                if (count <= 0) continue;
                playerPreviewItems.put(index, current.isEmpty() ? moving.copyWithCount(count)
                        : current.copyWithCount(current.getCount() + count));
                moving.shrink(count);
            }
        }
    }

    static void clearRemotePreview(StorageManagerGUIScreen screen) {
        final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = screen.playerPreviewItems;
        ItemStack remotePreviewCarried = screen.remotePreviewCarried;
        final Long2ObjectOpenHashMap<ItemStack> remotePreviewItems = screen.remotePreviewItems;
remotePreviewItems.clear();
        playerPreviewItems.clear();
        screen.remotePreviewCarried = null;
        clearVisualPreview(screen);
    }

    static void publishVisualPreview(StorageManagerGUIScreen screen) {
        final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = screen.playerPreviewItems;
        ItemStack remotePreviewCarried = screen.remotePreviewCarried;
        final Long2ObjectOpenHashMap<ItemStack> remotePreviewItems = screen.remotePreviewItems;
        final Int2ObjectOpenHashMap<ItemStack> visualPlayerPreviewItems = screen.visualPlayerPreviewItems;
        ItemStack visualRemotePreviewCarried = screen.visualRemotePreviewCarried;
        final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems = screen.visualRemotePreviewItems;
visualPlayerPreviewItems.clear();
        visualPlayerPreviewItems.putAll(playerPreviewItems);
        visualRemotePreviewItems.clear();
        visualRemotePreviewItems.putAll(remotePreviewItems);
        screen.visualRemotePreviewCarried = remotePreviewCarried;
    }

    static void clearVisualPreview(StorageManagerGUIScreen screen) {
        final Int2ObjectOpenHashMap<ItemStack> visualPlayerPreviewItems = screen.visualPlayerPreviewItems;
        ItemStack visualRemotePreviewCarried = screen.visualRemotePreviewCarried;
        final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems = screen.visualRemotePreviewItems;
visualPlayerPreviewItems.clear();
        visualRemotePreviewItems.clear();
        screen.visualRemotePreviewCarried = null;
    }

}
