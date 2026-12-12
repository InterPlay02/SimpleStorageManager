package net.interplay.simplestoragemanager.client.gui;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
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
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.logic.ManualInsertionRules;
import net.interplay.simplestoragemanager.logic.TerminalInsertionRules;
import net.interplay.simplestoragemanager.logic.TerminalScaleChoice;
import net.interplay.simplestoragemanager.logic.TerminalTitleLogic;
import net.interplay.simplestoragemanager.logic.UpgradeSlotRules;
import net.interplay.simplestoragemanager.network.TerminalClearCraftingPayload;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.network.TerminalLockTogglePayload;
import net.interplay.simplestoragemanager.network.TerminalNoticeDismissPayload;
import net.interplay.simplestoragemanager.network.TerminalOrganizePayload;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewRequestPayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2i;
import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen} (Fabric 1.21.8). */
final class ScreenDragPreview {
    private ScreenDragPreview() { }

    static boolean isManualDragStartAllowed(StorageManagerGUIScreen screen, ItemStack carried, boolean startInOriginInventory, boolean startInPlayerInventory) {
        if (!carried.isEmpty() && screen.view.locked()) {
        boolean carriedHasOrigin = false;

        for(TerminalViewPayload.OriginTarget origin : screen.view.originTargets()) {
        if (ItemStack.isSameItemSameComponents(origin.item(), carried)) {
        carriedHasOrigin = true;
        break;
        }
        }

        return !carriedHasOrigin ? true : ManualInsertionRules.isManualDragStartAllowed(screen.view.locked(), carriedHasOrigin, startInOriginInventory, startInPlayerInventory);
        } else {
        return true;
        }

    }

    static boolean isPlayerInventoryDragStartSlot(StorageManagerGUIScreen screen, int slotIndex) {
        return slotIndex >= screen.menu().mainInventoryStart && slotIndex < screen.menu().hotbarStart + 9;

    }

    static boolean isCraftingDragStartSlot(StorageManagerGUIScreen screen, int slotIndex) {
        return slotIndex >= screen.menu().craftingGridStart && slotIndex < screen.menu().craftingGridStart + 9;

    }

    static boolean isRemoteDragStartInOrigin(StorageManagerGUIScreen screen, RemoteHit hit) {
        ItemStack carried = screen.menu().getCarried();
        if (!carried.isEmpty() && screen.view.locked()) {
        List<TerminalViewPayload.OriginTarget> origins = screen.view.originTargets();
        boolean carriedHasOrigin = false;

        for(TerminalViewPayload.OriginTarget origin : origins) {
        if (ItemStack.isSameItemSameComponents(origin.item(), carried)) {
        carriedHasOrigin = true;
        break;
        }
        }

        if (!carriedHasOrigin) {
        return true;
        } else {
        UUID hitConnectionId = screen.remoteConnectionIds.get(screen.key(hit.section(), hit.slot()));
        UUID originConnectionId = null;

        for(TerminalViewPayload.OriginTarget origin : origins) {
        if (ItemStack.isSameItemSameComponents(origin.item(), carried)) {
        UUID candidate = screen.remoteConnectionIds.get(screen.key(origin.section(), origin.slot()));
        if (candidate != null) {
        originConnectionId = candidate;
        break;
        }
        }
        }

        return originConnectionId != null && hitConnectionId != null && hitConnectionId.equals(originConnectionId);
        }
        } else {
        return true;
        }

    }

    static void clearItemDragState(StorageManagerGUIScreen screen) {
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        screen.remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;

    }

    static void beginRemoteDrag(StorageManagerGUIScreen screen, RemoteHit hit, int button, boolean shift, boolean creative) {
        screen.itemDragButton = button;
        screen.itemDragShift = shift;
        screen.itemDragCreative = creative;
        screen.itemDragMoved = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = creative ? 2 : (button == 1 ? 1 : 0);
        screen.remoteDragShift = shift;
        screen.remoteDragInitialCarried = screen.menu().getCarried().copy();
        screen.remoteDragTargets.clear();
        screen.addRemoteDragTarget(hit);
        screen.updateCombinedPreview();

    }

    static void beginStaticDrag(StorageManagerGUIScreen screen, Slot slot, int button, boolean shift, boolean creative) {
        screen.itemDragButton = button;
        screen.itemDragShift = shift;
        screen.itemDragCreative = creative;
        screen.itemDragMoved = false;
        screen.itemDragStartSlot = slot.index;
        screen.itemDragSlots.clear();
        screen.itemDragSlots.add(slot.index);
        screen.remoteDragMode = creative ? 2 : (button == 1 ? 1 : 0);
        screen.remoteDragShift = shift;
        screen.remoteDragInitialCarried = screen.menu().getCarried().copy();
        screen.remoteDragTargets.clear();
        screen.updateCombinedPreview();

    }

    static void addStaticDragTarget(StorageManagerGUIScreen screen, Slot slot) {
        if (!screen.itemDragShift || screen.itemDragStartSlot >= 0) {
        if (slot != null && screen.itemDragSlots.size() < 256 && screen.itemDragSlots.add(slot.index)) {
        if (screen.itemDragSlots.size() > 1 || !screen.remoteDragTargets.isEmpty()) {
        screen.itemDragMoved = true;
        }

        screen.updateCombinedPreview();
        screen.finishDragWhenCarriedIsEmpty();
        }
        }

    }

    static void updateCombinedPreview(StorageManagerGUIScreen screen) {
        if (!screen.itemDragSlots.isEmpty()) {
        screen.updateStaticPreview();
        } else {
        screen.remotePreviewCarried = screen.remoteDragInitialCarried.copy();
        }

        if (!screen.remoteDragTargets.isEmpty()) {
        screen.updateRemotePreview();
        }

    }

    static void updateStaticPreview(StorageManagerGUIScreen screen) {
        screen.playerPreviewItems.clear();
        ItemStack remaining = screen.menu().getCarried().copy();
        if (!screen.itemDragShift && !remaining.isEmpty()) {
        Int2ObjectOpenHashMap<ItemStack> working = new Int2ObjectOpenHashMap<>();
        List<Integer> eligible = new ArrayList<>();

        for(int index : screen.itemDragSlots) {
        Slot slot = screen.menu().slots.get(index);
        ItemStack existing = slot.getItem().copy();
        if (screen.menu().canDragTo(slot) && slot.mayPlace(remaining) && (existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, remaining)) && (screen.itemDragCreative || remaining.getCount() > eligible.size())) {
        int limit = Math.min(remaining.getMaxStackSize(), slot.getMaxStackSize(remaining));
        if (limit > (existing.isEmpty() ? 0 : existing.getCount())) {
        eligible.add(index);
        working.put(index, existing);
        }
        }
        }

        if (screen.itemDragCreative) {
        if (screen.player.getAbilities().instabuild) {
        for(int index : eligible) {
        Slot slot = screen.menu().slots.get(index);
        int count = Math.min(remaining.getCount(), slot.getMaxStackSize(remaining));
        ItemStack existing = working.get(index);
        working.put(index, existing.isEmpty() ? remaining.copyWithCount(count) : existing.copyWithCount(Math.max(existing.getCount(), count)));
        }
        }
        } else {
        int amount = screen.itemDragButton == 1 ? 1 : (eligible.isEmpty() ? 0 : remaining.getCount() / eligible.size());

        for(int index : eligible) {
        if (remaining.isEmpty() || amount <= 0) {
        break;
        }

        Slot slot = screen.menu().slots.get(index);
        ItemStack existing = working.get(index);
        int currentCount = existing.isEmpty() ? 0 : existing.getCount();
        int limit = Math.min(remaining.getMaxStackSize(), slot.getMaxStackSize(remaining));
        int inserted = Math.min(amount, limit - currentCount);
        if (inserted > 0) {
        working.put(index, existing.isEmpty() ? remaining.copyWithCount(inserted) : existing.copyWithCount(currentCount + inserted));
        remaining.shrink(inserted);
        }
        }
        }

        screen.playerPreviewItems.putAll(working);
        screen.remotePreviewCarried = screen.itemDragCreative ? screen.remoteDragInitialCarried.copy() : remaining;
        screen.publishVisualPreview();
        } else {
        if (screen.itemDragShift) {
        screen.updateShiftPreview();
        }

        screen.remotePreviewCarried = remaining;
        }

    }

    static void updateShiftPreview(StorageManagerGUIScreen screen) {
        if (screen.isUpgradeExtractionShiftDrag()) {
        screen.playerPreviewItems.clear();
        screen.remotePreviewItems.clear();
        screen.updateUpgradeExtractionPreview();
        screen.publishVisualPreview();
        }

        screen.latestShiftPreviewRequestId = ++screen.nextShiftPreviewRequestId;
        ClientPlayNetworking.send(new TerminalShiftDragPreviewRequestPayload(screen.latestShiftPreviewRequestId, List.copyOf(screen.itemDragSlots)));

    }

    static boolean isUpgradeExtractionShiftDrag(StorageManagerGUIScreen screen) {
        return screen.itemDragShift && screen.itemDragStartSlot >= screen.menu().upgradeStart && screen.itemDragStartSlot < screen.menu().upgradeStart + 3 && !screen.itemDragSlots.isEmpty() && screen.itemDragSlots.stream().allMatch((index) -> index >= screen.menu().upgradeStart && index < screen.menu().upgradeStart + 3);

    }

    static void updateUpgradeExtractionPreview(StorageManagerGUIScreen screen) {
        boolean hasLevel2 = !(screen.menu().slots.get(screen.menu().upgradeStart + 1)).getItem().isEmpty();
        boolean hasLevel3 = !(screen.menu().slots.get(screen.menu().upgradeStart + 0)).getItem().isEmpty();
        Int2ObjectOpenHashMap<ItemStack> playerStacks = new Int2ObjectOpenHashMap<>();
        Int2ObjectOpenHashMap<ItemStack> originalPlayerStacks = new Int2ObjectOpenHashMap<>();

        for(int index = screen.menu().mainInventoryStart; index < screen.menu().hotbarStart + 9; ++index) {
        if (!screen.menu().isTerminalSlot(index)) {
        ItemStack stack = (screen.menu().slots.get(index)).getItem().copy();
        playerStacks.put(index, stack);
        originalPlayerStacks.put(index, stack.copy());
        }
        }

        for(int sourceIndex : screen.itemDragSlots) {
        int upgradeSlot = sourceIndex - screen.menu().upgradeStart;
        if (UpgradeSlotRules.canRemove(upgradeSlot, hasLevel2, hasLevel3)) {
        ItemStack source = (screen.menu().slots.get(sourceIndex)).getItem().copy();
        if (!source.isEmpty()) {
        ItemStack moving = source.copy();

        for(int pass = 0; pass < 2 && !moving.isEmpty(); ++pass) {
        for(int targetIndex = screen.menu().mainInventoryStart; targetIndex < screen.menu().hotbarStart + 9 && !moving.isEmpty(); ++targetIndex) {
        Slot target = screen.menu().slots.get(targetIndex);
        if (!screen.menu().isTerminalSlot(targetIndex) && target.mayPlace(moving)) {
        ItemStack existing = playerStacks.get(targetIndex);
        if ((pass != 0 || !existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, moving)) && (pass != 1 || existing.isEmpty())) {
        int currentCount = existing.isEmpty() ? 0 : existing.getCount();
        int limit = Math.min(moving.getMaxStackSize(), target.getMaxStackSize(moving));
        int accepted = Math.min(moving.getCount(), Math.max(0, limit - currentCount));
        if (accepted > 0) {
        playerStacks.put(targetIndex, existing.isEmpty() ? moving.copyWithCount(accepted) : existing.copyWithCount(currentCount + accepted));
        moving.shrink(accepted);
        }
        }
        }
        }
        }

        if (moving.getCount() != source.getCount()) {
        screen.playerPreviewItems.put(sourceIndex, moving);
        }

        if (moving.isEmpty()) {
        if (upgradeSlot == 0) {
        hasLevel3 = false;
        }

        if (upgradeSlot == 1) {
        hasLevel2 = false;
        }
        }
        }
        }
        }

        for (Int2ObjectMap.Entry<ItemStack> entry : playerStacks.int2ObjectEntrySet()) {
        if (!ItemStack.matches(originalPlayerStacks.get(entry.getIntKey()), entry.getValue())) {
        screen.playerPreviewItems.put(entry.getIntKey(), entry.getValue());
        }
        }

    }

    static void applyShiftDragPreview(StorageManagerGUIScreen screen, TerminalShiftDragPreviewPayload payload) {
        if ((screen.itemDragShift || screen.shiftDragCommitPending) && payload.requestId() == screen.latestShiftPreviewRequestId) {
        screen.appliedShiftPreviewRequestId = payload.requestId();
        boolean applies = payload.complete() || !screen.itemDragShift && !screen.shiftDragCommitPending;
        if (applies) {
        screen.playerPreviewItems.clear();
        screen.remotePreviewItems.clear();
        screen.visualPlayerPreviewItems.clear();
        screen.visualRemotePreviewItems.clear();
        screen.visualRemotePreviewCarried = null;
        }

        if (payload.complete()) {
        for(TerminalShiftDragPreviewPayload.RemoteResult destination : payload.destinations()) {
        long slotKey = screen.key(destination.section(), destination.slot());
        if (!destination.connectionId().equals(screen.remoteConnectionIds.get(slotKey)) || destination.storageSlot() != screen.remoteStorageSlots.getOrDefault(slotKey, -1)) {
        screen.cancelPendingShiftDrag();
        screen.requestView(screen.view.scrollOffset());
        return;
        }
        }

        for(TerminalShiftDragPreviewPayload.SourceResult source : payload.sources()) {
        if (source.menuSlot() >= 0 && source.menuSlot() < screen.menu().slots.size()) {
        screen.playerPreviewItems.put(source.menuSlot(), source.remaining());
        }
        }

        for(TerminalShiftDragPreviewPayload.PlayerResult destination : payload.playerDestinations()) {
        if (destination.menuSlot() >= 0 && destination.menuSlot() < screen.menu().slots.size()) {
        screen.playerPreviewItems.put(destination.menuSlot(), destination.stack());
        }
        }

        for(TerminalShiftDragPreviewPayload.RemoteResult destination : payload.destinations()) {
        screen.remotePreviewItems.put(screen.key(destination.section(), destination.slot()), destination.stack());
        }

        screen.publishVisualPreview();
        }

        if (screen.shiftDragCommitPending) {
        screen.sendShiftDragCommit();
        }

        }

    }

    static void finishItemDrag(StorageManagerGUIScreen screen) {
        boolean shiftOperation = screen.itemDragShift && (!screen.itemDragSlots.isEmpty() || !screen.remoteDragTargets.isEmpty());
        if (shiftOperation && screen.pendingOperationSequence == 0L) {
        screen.pendingOperationSequence = ++screen.nextOperationSequence;
        }

        if (shiftOperation && (!screen.isUpgradeExtractionShiftDrag() || !screen.itemDragMoved) && !screen.itemDragSlots.isEmpty() && screen.appliedShiftPreviewRequestId != screen.latestShiftPreviewRequestId) {
        screen.shiftDragCommitPending = true;
        screen.itemDragButton = -1;
        } else {
        if (!screen.itemDragSlots.isEmpty() && screen.itemDragShift) {
        screen.sendShiftDragCommit();
        } else if (!screen.itemDragSlots.isEmpty() && !screen.itemDragCreative && screen.itemDragMoved) {
        int type = screen.remoteDragMode;
        screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, -999, AbstractContainerMenu.getQuickcraftMask(0, type), ClickType.QUICK_CRAFT, screen.player);

        for(int slotIndex : screen.itemDragSlots) {
        screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, slotIndex, AbstractContainerMenu.getQuickcraftMask(1, type), ClickType.QUICK_CRAFT, screen.player);
        }

        screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, -999, AbstractContainerMenu.getQuickcraftMask(2, type), ClickType.QUICK_CRAFT, screen.player);
        } else if (!screen.itemDragSlots.isEmpty() && !screen.itemDragMoved && screen.itemDragStartSlot >= 0) {
        screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, screen.itemDragStartSlot, screen.itemDragCreative ? screen.itemDragButton : (screen.itemDragButton == 1 ? 1 : 0), screen.itemDragShift ? ClickType.QUICK_MOVE : (screen.itemDragCreative ? ClickType.CLONE : ClickType.PICKUP), screen.player);
        }

        boolean hasRemoteTargets = !screen.remoteDragTargets.isEmpty();
        if (!screen.itemDragCreative || !hasRemoteTargets && screen.itemDragSlots.isEmpty()) {
        if (hasRemoteTargets) {
        TerminalStorageClickPayload.SlotTarget first = (TerminalStorageClickPayload.SlotTarget)screen.remoteDragTargets.get(0);
        boolean sendBatch = screen.itemDragMoved || screen.remoteDragShift;
        ClientPlayNetworking.send(sendBatch ? new TerminalStorageClickPayload(first.section(), first.slot(), screen.remoteDragMode, screen.remoteDragShift, List.copyOf(screen.remoteDragTargets), List.of(), screen.remoteDragShift ? screen.pendingOperationSequence : 0L) : new TerminalStorageClickPayload(first.section(), first.slot(), screen.remoteDragMode, false));
        }
        } else if (screen.itemDragMoved) {
        TerminalStorageClickPayload.SlotTarget first = hasRemoteTargets ? (TerminalStorageClickPayload.SlotTarget)screen.remoteDragTargets.get(0) : new TerminalStorageClickPayload.SlotTarget(-1, -1);
        ClientPlayNetworking.send(new TerminalStorageClickPayload(first.section(), first.slot(), 2, false, List.copyOf(screen.remoteDragTargets), List.copyOf(screen.itemDragSlots)));
        } else if (hasRemoteTargets) {
        TerminalStorageClickPayload.SlotTarget target = (TerminalStorageClickPayload.SlotTarget)screen.remoteDragTargets.get(0);
        ClientPlayNetworking.send(new TerminalStorageClickPayload(target.section(), target.slot(), 2, false));
        }

        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        screen.remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
        if (!hasRemoteTargets && !shiftOperation) {
        screen.clearRemotePreview();
        }

        }

    }

    static void sendShiftDragCommit(StorageManagerGUIScreen screen) {
        ClientPlayNetworking.send(new TerminalStorageClickPayload(-1, -1, 0, true, List.of(), List.copyOf(screen.itemDragSlots), screen.pendingOperationSequence, screen.isUpgradeExtractionShiftDrag() && screen.itemDragMoved ? 0L : screen.latestShiftPreviewRequestId));
        screen.shiftDragCommitPending = false;
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        screen.remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;

    }

    static void cancelPendingShiftDrag(StorageManagerGUIScreen screen) {
        screen.shiftDragCommitPending = false;
        screen.pendingOperationSequence = 0L;
        screen.itemDragButton = -1;
        screen.itemDragShift = false;
        screen.itemDragMoved = false;
        screen.itemDragCreative = false;
        screen.itemDragStartSlot = -1;
        screen.itemDragSlots.clear();
        screen.remoteDragMode = 0;
        screen.remoteDragShift = false;
        screen.remoteDragTargets.clear();
        screen.remoteDragInitialCarried = ItemStack.EMPTY;
        screen.clearRemotePreview();

    }

    static void addRemoteDragTarget(StorageManagerGUIScreen screen, RemoteHit hit) {
        if (!screen.itemDragShift || screen.itemDragStartSlot < 0) {
        if (hit != null && screen.remoteDragTargets.size() < 256) {
        TerminalStorageClickPayload.SlotTarget target = new TerminalStorageClickPayload.SlotTarget(hit.section(), hit.slot());
        if (!screen.remoteDragTargets.contains(target)) {
        if (!screen.remoteDragTargets.isEmpty() || !screen.itemDragSlots.isEmpty()) {
        screen.itemDragMoved = true;
        }

        screen.remoteDragTargets.add(target);
        screen.updateCombinedPreview();
        screen.finishDragWhenCarriedIsEmpty();
        }

        }
        }

    }

    static void finishDragWhenCarriedIsEmpty(StorageManagerGUIScreen screen) {
        if (screen.itemDragMoved && !screen.itemDragShift && !screen.itemDragCreative && screen.remotePreviewCarried != null && screen.remotePreviewCarried.isEmpty()) {
        if (screen.itemDragButton == 1 || screen.itemDragButton == 0 && screen.eligibleDragSlotCount() >= screen.remoteDragInitialCarried.getCount()) {
        screen.finishItemDrag();
        }

        }

    }

    static int eligibleDragSlotCount(StorageManagerGUIScreen screen) {
        int eligible = 0;
        ItemStack carried = screen.remoteDragInitialCarried;

        for(int index : screen.itemDragSlots) {
        Slot slot = screen.menu().slots.get(index);
        ItemStack existing = slot.getItem();
        if (screen.menu().canDragTo(slot) && slot.mayPlace(carried) && (existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, carried)) && slot.getMaxStackSize(carried) > (existing.isEmpty() ? 0 : existing.getCount())) {
        ++eligible;
        }
        }

        for(TerminalStorageClickPayload.SlotTarget target : screen.remoteDragTargets) {
        long slotKey = screen.key(target.section(), target.slot());
        ItemStack existing = screen.remoteItems.getOrDefault(slotKey, ItemStack.EMPTY);
        if ((existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, carried)) && screen.remoteSlotLimit(slotKey, carried) > (existing.isEmpty() ? 0 : existing.getCount())) {
        ++eligible;
        }
        }

        return eligible;

    }

    static void updateRemotePreview(StorageManagerGUIScreen screen) {
        screen.remotePreviewItems.clear();
        ItemStack remaining = screen.itemDragSlots.isEmpty() ? screen.remoteDragInitialCarried.copy() : (screen.remotePreviewCarried == null ? screen.remoteDragInitialCarried.copy() : screen.remotePreviewCarried.copy());
        if (screen.remoteDragShift) {
        screen.playerPreviewItems.clear();

        for(int index = screen.menu().mainInventoryStart; index < screen.menu().hotbarStart + 9; ++index) {
        screen.playerPreviewItems.put(index, (screen.menu().slots.get(index)).getItem().copy());
        }

        for(TerminalStorageClickPayload.SlotTarget target : screen.remoteDragTargets) {
        long slotKey = screen.key(target.section(), target.slot());
        ItemStack source = (screen.remoteItems.getOrDefault(slotKey, ItemStack.EMPTY)).copy();
        if (!source.isEmpty()) {
        int requested = TerminalInsertionRules.shiftExtractionCount(source.getCount(), source.getMaxStackSize());
        ItemStack moving = source.copyWithCount(requested);
        screen.insertPreviewIntoPlayerInventory(moving);
        source.shrink(requested - moving.getCount());
        screen.remotePreviewItems.put(slotKey, source);
        }
        }

        screen.remotePreviewCarried = ItemStack.EMPTY;
        screen.publishVisualPreview();
        } else {
        List<TerminalStorageClickPayload.SlotTarget> eligible = new ArrayList<>();
        Long2ObjectOpenHashMap<ItemStack> working = new Long2ObjectOpenHashMap<>();

        for(TerminalStorageClickPayload.SlotTarget target : screen.remoteDragTargets) {
        long slotKey = screen.key(target.section(), target.slot());
        ItemStack existing = (screen.remoteItems.getOrDefault(slotKey, ItemStack.EMPTY)).copy();
        if ((existing.isEmpty() || !remaining.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) && (remaining.isEmpty() || existing.getCount() < screen.remoteSlotLimit(slotKey, remaining))) {
        eligible.add(target);
        working.put(slotKey, existing);
        }
        }

        if (!remaining.isEmpty()) {
        if (screen.remoteDragMode == 2 && screen.player.getAbilities().instabuild) {
        for(TerminalStorageClickPayload.SlotTarget target : eligible) {
        long slotKey = screen.key(target.section(), target.slot());
        ItemStack existing = working.get(slotKey);
        int limit = screen.remoteSlotLimit(slotKey, remaining);
        int count = Math.min(remaining.getCount(), limit);
        if (count > 0) {
        if (existing.isEmpty()) {
        working.put(slotKey, remaining.copyWithCount(count));
        } else {
        working.put(slotKey, existing.copyWithCount(Math.max(existing.getCount(), count)));
        }
        }
        }
        } else {
        int amount = screen.remoteDragMode == 1 ? 1 : (eligible.isEmpty() ? 0 : remaining.getCount() / eligible.size());

        for(TerminalStorageClickPayload.SlotTarget target : eligible) {
        if (remaining.isEmpty() || amount <= 0) {
        break;
        }

        long slotKey = screen.key(target.section(), target.slot());
        ItemStack existing = working.get(slotKey);
        int currentCount = existing.isEmpty() ? 0 : existing.getCount();
        int inserted = Math.min(amount, screen.remoteSlotLimit(slotKey, remaining) - currentCount);
        if (inserted > 0) {
        working.put(slotKey, existing.isEmpty() ? remaining.copyWithCount(inserted) : existing.copyWithCount(currentCount + inserted));
        remaining.shrink(inserted);
        }
        }
        }

        screen.remotePreviewItems.putAll(working);
        screen.remotePreviewCarried = screen.remoteDragMode == 2 ? screen.remoteDragInitialCarried.copy() : remaining;
        screen.publishVisualPreview();
        }
        }

    }

    static void insertPreviewIntoPlayerInventory(StorageManagerGUIScreen screen, ItemStack moving) {
        for(int pass = 0; pass < 2 && !moving.isEmpty(); ++pass) {
        for(int index = screen.menu().mainInventoryStart; index < screen.menu().hotbarStart + 9 && !moving.isEmpty(); ++index) {
        Slot slot = screen.menu().slots.get(index);
        if (!screen.menu().isTerminalSlot(index) && slot.mayPlace(moving)) {
        ItemStack current = screen.playerPreviewItems.get(index);
        if ((pass != 0 || !current.isEmpty() && ItemStack.isSameItemSameComponents(current, moving)) && (pass != 1 || current.isEmpty())) {
        int limit = Math.min(moving.getMaxStackSize(), slot.getMaxStackSize(moving));
        int available = limit - (current.isEmpty() ? 0 : current.getCount());
        int count = Math.min(moving.getCount(), available);
        if (count > 0) {
        screen.playerPreviewItems.put(index, current.isEmpty() ? moving.copyWithCount(count) : current.copyWithCount(current.getCount() + count));
        moving.shrink(count);
        }
        }
        }
        }
        }

    }

    static void clearRemotePreview(StorageManagerGUIScreen screen) {
        screen.remotePreviewItems.clear();
        screen.playerPreviewItems.clear();
        screen.remotePreviewCarried = null;
        screen.clearVisualPreview();

    }

    static void publishVisualPreview(StorageManagerGUIScreen screen) {
        screen.visualPlayerPreviewItems.clear();
        screen.visualPlayerPreviewItems.putAll(screen.playerPreviewItems);
        screen.visualRemotePreviewItems.clear();
        screen.visualRemotePreviewItems.putAll(screen.remotePreviewItems);
        screen.visualRemotePreviewCarried = screen.remotePreviewCarried;

    }

    static void clearVisualPreview(StorageManagerGUIScreen screen) {
        screen.visualPlayerPreviewItems.clear();
        screen.visualRemotePreviewItems.clear();
        screen.visualRemotePreviewCarried = null;

    }

}
