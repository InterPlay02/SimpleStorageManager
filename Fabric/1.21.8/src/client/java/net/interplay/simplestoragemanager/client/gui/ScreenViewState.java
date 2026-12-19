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
final class ScreenViewState {
    private ScreenViewState() { }

    static void setSectionLabel(StorageManagerGUIScreen screen, int sectionIndex, Component label) {
        if (!screen.view.sections().isEmpty()) {
        if (sectionIndex >= 0 && sectionIndex < screen.view.sections().size()) {
        List<TerminalViewPayload.Section> sections = new ArrayList<>(screen.view.sections());
        TerminalViewPayload.Section current = sections.get(sectionIndex);
        sections.set(sectionIndex, new TerminalViewPayload.Section(label, current.coordinate(), current.status(), current.slotCount(), current.filterItems(), current.filterMode(), current.searchResults()));
        screen.view = new TerminalViewPayload(screen.view.big(), screen.view.scrollOffset(), screen.view.maxScroll(), sections, screen.view.visibleSlots(), screen.view.notices(), screen.view.locked(), screen.view.originTargets(), screen.view.operationSequence(), screen.view.playerSlots(), screen.view.canMutateInventories(), screen.view.advanced(), screen.view.ownerName());
        ++screen.layoutRevision;
        }
        }

    }

    static void applyView(StorageManagerGUIScreen screen, TerminalViewPayload payload) {
        if (payload.operationSequence() >= screen.pendingOperationSequence && payload.operationSequence() >= screen.lastAppliedOperationSequence) {
        if (screen.pendingOperationSequence <= 0L || payload.operationSequence() != screen.pendingOperationSequence || !payload.playerSlots().isEmpty()) {
        if (screen.itemDragShift || screen.shiftDragCommitPending) {
        screen.cancelPendingShiftDrag();
        }

        screen.view = payload;
        screen.lastAppliedOperationSequence = Math.max(screen.lastAppliedOperationSequence, payload.operationSequence());
        ++screen.layoutRevision;
        screen.remoteItems.clear();
        screen.remoteSlotLimits.clear();
        screen.remoteConnectionIds.clear();
        screen.remoteStorageSlots.clear();

        for(TerminalViewPayload.VisibleSlot slot : payload.visibleSlots()) {
        long slotKey = screen.key(slot.section(), slot.slot());
        screen.remoteItems.put(slotKey, slot.stack());
        screen.remoteSlotLimits.put(slotKey, slot.slotLimit());
        screen.remoteConnectionIds.put(slotKey, slot.connectionId());
        screen.remoteStorageSlots.put(slotKey, slot.storageSlot());
        }

        screen.applyOriginSlotLimits(payload);
        if (screen.pendingOperationSequence > 0L && payload.operationSequence() >= screen.pendingOperationSequence && !payload.playerSlots().isEmpty()) {
        for(TerminalViewPayload.PlayerSlot slot : payload.playerSlots()) {
        if (slot.slot() >= 0 && slot.slot() < screen.menu().slots.size()) {
        (screen.menu().slots.get(slot.slot())).set(slot.stack());
        }
        }

        screen.pendingOperationSequence = 0L;
        screen.clearRemotePreview();
        } else if (screen.pendingOperationSequence == 0L && screen.itemDragButton < 0) {
        screen.clearRemotePreview();
        }

        }
        }

    }

    static void applyOriginSlotLimits(StorageManagerGUIScreen screen, TerminalViewPayload payload) {
        for(TerminalViewPayload.OriginTarget target : payload.originTargets()) {
        if (target.section() >= 0 && target.slot() >= 0 && target.slotLimit() > 0) {
        screen.remoteSlotLimits.put(screen.key(target.section(), target.slot()), target.slotLimit());
        }
        }

    }

    static void applyConnectionStatus(StorageManagerGUIScreen screen, TerminalConnectionStatusPayload payload) {
        if (screen.itemDragShift || screen.shiftDragCommitPending) {
        screen.cancelPendingShiftDrag();
        }

        int sectionIndex = payload.section();
        if (sectionIndex >= 0 && sectionIndex < screen.view.sections().size()) {
        List<TerminalViewPayload.Section> sections = new ArrayList<>(screen.view.sections());
        TerminalViewPayload.Section current = sections.get(sectionIndex);
        sections.set(sectionIndex, new TerminalViewPayload.Section(payload.label(), current.coordinate(), payload.status(), current.slotCount(), current.filterItems(), current.filterMode(), current.searchResults()));
        List<TerminalViewPayload.VisibleSlot> visibleSlots = new ArrayList<>();

        for(TerminalViewPayload.VisibleSlot slot : screen.view.visibleSlots()) {
        if (slot.section() != sectionIndex) {
        visibleSlots.add(slot);
        }
        }

        visibleSlots.addAll(payload.visibleSlots());
        screen.view = new TerminalViewPayload(screen.view.big(), screen.view.scrollOffset(), screen.view.maxScroll(), sections, visibleSlots, screen.view.notices(), screen.view.locked(), screen.view.originTargets(), screen.view.operationSequence(), screen.view.playerSlots(), screen.view.canMutateInventories(), screen.view.advanced(), screen.view.ownerName());
        ++screen.layoutRevision;
        screen.remoteItems.keySet().removeIf((key) -> (int)(key >> 32) == sectionIndex);
        screen.remoteSlotLimits.keySet().removeIf((key) -> (int)(key >> 32) == sectionIndex);
        screen.remoteConnectionIds.keySet().removeIf((key) -> (int)(key >> 32) == sectionIndex);
        screen.remoteStorageSlots.keySet().removeIf((key) -> (int)(key >> 32) == sectionIndex);

        for(TerminalViewPayload.VisibleSlot slot : payload.visibleSlots()) {
        long slotKey = screen.key(slot.section(), slot.slot());
        screen.remoteItems.put(slotKey, slot.stack());
        screen.remoteSlotLimits.put(slotKey, slot.slotLimit());
        screen.remoteConnectionIds.put(slotKey, slot.connectionId());
        screen.remoteStorageSlots.put(slotKey, slot.storageSlot());
        }

        screen.applyOriginSlotLimits(screen.view);
        if (payload.refreshView()) {
        screen.requestView(screen.view.scrollOffset());
        }

        } else {
        if (payload.refreshView()) {
        screen.requestView(screen.view.scrollOffset());
        }

        }

    }

}
