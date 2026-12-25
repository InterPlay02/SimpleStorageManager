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
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2i;
import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen} (Fabric 1.21.8). */
final class ScreenInputHandling {
    private ScreenInputHandling() { }

    static boolean hasShiftDown() {
        return net.interplay.simplestoragemanager.client.ClientShiftKey.isDown();
    }

    static Boolean mouseClicked(StorageManagerGUIScreen screen, MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        boolean shift = event.hasShiftDown();
        if (screen.sectionMenuOpen) {
        screen.handleSectionMenuClick(mouseX, mouseY, button, screen.sectionMenuSourceButton);
        return true;
        } else {
        if (!screen.isInside(screen.variant.searchArea(), mouseX, mouseY) && screen.searchBar != null && screen.searchBar.isFocused()) {
        screen.setFocused(null);
        }

        if (screen.isInside(screen.variant.searchArea(), mouseX, mouseY)) {
        if (button == 1 && screen.searchBar != null) {
        screen.searchBar.setValue("");
        screen.setFocused(screen.searchBar);
        return true;
        } else {
        return null;
        }
        } else if (screen.editingSection >= 0 && screen.titleEditBox != null && screen.titleEditBox.isFocused()) {
        boolean insideBox = mouseX >= (double)screen.titleEditBox.getX() && mouseX < (double)(screen.titleEditBox.getX() + screen.titleEditBox.getWidth()) && mouseY >= (double)screen.titleEditBox.getY() && mouseY < (double)(screen.titleEditBox.getY() + screen.titleEditBox.getHeight());
        if (insideBox) {
        return null;
        } else {
        screen.cancelTitleEdit();
        return true;
        }
        } else if (screen.pendingOperationSequence > 0L && button == 0 && shift) {
        return true;
        } else if (screen.isPointInside(screen.variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE, mouseX, mouseY)) {
        if (button == 0) {
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        ClientPlayNetworking.send(new TerminalLockTogglePayload());
        }

        return true;
        } else if (screen.isPointInside(screen.variant.cross(), TerminalScreenLayout.BUTTON_SIZE, mouseX, mouseY)) {
        if (button == 0) {
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }

        ClientPlayNetworking.send(new TerminalClearCraftingPayload());
        return true;
        } else {
        SectionButtonHit sectionButton = screen.sectionButtonHit(mouseX, mouseY);
        if (sectionButton != null) {
        int sourceSection = sectionButton.section();
        if (button == 1) {
        screen.openSectionMenu(sectionButton.kind(), sourceSection, mouseX, mouseY);
        } else if (sectionButton.kind() == SECTION_BUTTON_FILTER) {
        screen.toggleFilterEditMode(sourceSection);
        } else if (sectionButton.kind() == SECTION_BUTTON_ORGANIZE) {
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        int option = screen.sectionMenuSelectedOrganizeFor(sourceSection);
        ClientPlayNetworking.send(new TerminalOrganizePayload(sourceSection, option));
        }

        screen.handleSectionButtonClick(button);
        return true;
        } else {
        int clickedTitleSection = screen.titleSectionAt(mouseX, mouseY);
        if (clickedTitleSection >= 0) {
        screen.handleTitleClick(clickedTitleSection, mouseX, mouseY, button);
        return true;
        } else if (screen.clickNotice(mouseX, mouseY)) {
        return true;
        } else {
        RemoteHit remoteHit = screen.remoteHitAt(mouseX, mouseY);
        if (remoteHit != null && screen.isFilterEditing(remoteHit.section())) {
        screen.handleFilterSlotClick(remoteHit.section(), remoteHit.slot(), button);
        return true;
        } else if (remoteHit != null) {
        if (!screen.view.canMutateInventories()) {
        return true;
        } else if (screen.isCreativePickButton(event)) {
        if (!screen.menu().getCarried().isEmpty()) {
        screen.beginRemoteDrag(remoteHit, button, false, true);
        return true;
        } else {
        if (!remoteHit.stack().isEmpty()) {
        ClientPlayNetworking.send(new TerminalStorageClickPayload(remoteHit.section(), remoteHit.slot(), 2, false));
        }

        return true;
        }
        } else if (button != 0 && button != 1) {
        return true;
        } else {
        int remoteButton = button == 1 ? 1 : 0;
        boolean shiftRemoval = button == 0 && shift && screen.menu().getCarried().isEmpty();
        if (!shiftRemoval && (shift || screen.menu().getCarried().isEmpty()) && (button != 0 || screen.menu().getCarried().isEmpty())) {
        ClientPlayNetworking.send(new TerminalStorageClickPayload(remoteHit.section(), remoteHit.slot(), remoteButton, shiftRemoval));
        return true;
        } else {
        screen.beginRemoteDrag(remoteHit, button, shiftRemoval, false);
        return true;
        }
        }
        } else {
        Slot staticSlot = screen.staticSlotAt(mouseX, mouseY);
        if (staticSlot != null) {
        if (screen.menu().isTerminalSlot(staticSlot.index)) {
        return true;
        } else if (screen.isCreativePickButton(event)) {
        if (screen.menu().getCarried().isEmpty()) {
        if (staticSlot.index < screen.menu().upgradeStart || staticSlot.index >= screen.menu().upgradeStart + 3 && staticSlot.index != screen.menu().craftingResultIndex) {
        screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, staticSlot.index, button, ClickType.CLONE, screen.player);
        }
        } else if (screen.menu().canDragTo(staticSlot)) {
        screen.beginStaticDrag(staticSlot, button, false, true);
        }

        return true;
        } else if (button != 0 && button != 1) {
        return true;
        } else if (button == 0 && shift && screen.menu().getCarried().isEmpty()) {
        if (!screen.view.canMutateInventories()) {
        return true;
        } else {
        screen.beginStaticDrag(staticSlot, button, true, false);
        return true;
        }
        } else if (!shift && !screen.menu().getCarried().isEmpty() && screen.menu().canDragTo(staticSlot)) {
        screen.beginStaticDrag(staticSlot, button, false, false);
        return true;
        } else {
        screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, staticSlot.index, button == 1 ? 1 : 0, shift && button == 0 ? ClickType.QUICK_MOVE : ClickType.PICKUP, screen.player);
        return true;
        }
        } else if (screen.editingSection >= 0) {
        return true;
        } else if (screen.isInside(screen.variant.scrollTrack(), mouseX, mouseY)) {
        screen.draggingScroller = screen.view.maxScroll() > 0;
        screen.updateScroll(mouseY);
        return true;
        } else {
        return null;
        }
        }
        }
        }
        }
        }

    }

    static boolean isCreativePickButton(StorageManagerGUIScreen screen, MouseButtonEvent event) {
        return screen.player.getAbilities().instabuild && screen.mc().options.keyPickItem.matchesMouse(event);

    }

    static Boolean mouseDragged(StorageManagerGUIScreen screen, MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (!screen.filterEditSections.isEmpty() && button == 0 && screen.menu().getCarried().isEmpty()) {
        RemoteHit hit = screen.remoteHitAt(mouseX, mouseY);
        if (hit != null && screen.isFilterEditing(hit.section())) {
        screen.clearFilterSlot(hit.section(), hit.slot());
        return true;
        }
        }

        if (screen.itemDragButton >= 0 && button == screen.itemDragButton) {
        if (!screen.itemDragMoved && !screen.itemDragShift && !screen.itemDragCreative && !screen.menu().getCarried().isEmpty()) {
        if (screen.itemDragStartSlot < 0) {
        if (!screen.remoteDragTargets.isEmpty()) {
        TerminalStorageClickPayload.SlotTarget startTarget = (TerminalStorageClickPayload.SlotTarget)screen.remoteDragTargets.get(0);
        RemoteHit startHit = new RemoteHit(startTarget.section(), startTarget.slot(), ItemStack.EMPTY);
        if (!screen.isManualDragStartAllowed(screen.menu().getCarried(), screen.isRemoteDragStartInOrigin(startHit), false)) {
        screen.clearItemDragState();
        return true;
        }
        }
        } else if (!screen.isManualDragStartAllowed(screen.menu().getCarried(), false, screen.isPlayerInventoryDragStartSlot(screen.itemDragStartSlot) || screen.isCraftingDragStartSlot(screen.itemDragStartSlot))) {
        screen.clearItemDragState();
        return true;
        }
        }

        screen.addStaticDragTarget(screen.staticSlotAt(mouseX, mouseY));
        if (screen.itemDragButton < 0) {
        return true;
        } else {
        screen.addRemoteDragTarget(screen.remoteHitAt(mouseX, mouseY));
        return true;
        }
        } else if (screen.draggingScroller) {
        screen.updateScroll(mouseY);
        return true;
        } else {
        return null;
        }

    }

    static Boolean mouseReleased(StorageManagerGUIScreen screen, MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (screen.itemDragButton >= 0 && button == screen.itemDragButton) {
        screen.addStaticDragTarget(screen.staticSlotAt(mouseX, mouseY));
        if (screen.itemDragButton < 0) {
        return true;
        } else {
        screen.addRemoteDragTarget(screen.remoteHitAt(mouseX, mouseY));
        if (screen.itemDragButton < 0) {
        return true;
        } else {
        screen.finishItemDrag();
        return true;
        }
        }
        } else if (screen.draggingScroller) {
        screen.draggingScroller = false;
        return true;
        } else {
        return null;
        }

    }

    static void updateScroll(StorageManagerGUIScreen screen, double mouseY) {
        if (screen.editingSection < 0) {
        int travel = screen.variant.scrollTrack().height() - 15;
        if (travel > 0 && screen.view.maxScroll() > 0) {
        int next = (int)((mouseY - (double)screen.top() - (double)screen.variant.scrollTrack().top() - (double)7.5F) / (double)travel * (double)screen.view.maxScroll());
        next = Math.max(0, Math.min(screen.view.maxScroll(), next));
        screen.requestView(next);
        }
        }

    }

    static Boolean mouseScrolled(StorageManagerGUIScreen screen, double mouseX, double mouseY, double scrollX, double scrollY) {
        if (screen.editingSection >= 0) {
        return true;
        } else if (!screen.isInside(screen.variant.contentArea(), mouseX, mouseY) && !screen.isInside(screen.variant.scrollTrack(), mouseX, mouseY)) {
        return null;
        } else {
        int speed = SimplestoragemanagerConfig.syncedScrollSpeed();
        screen.requestView(screen.view.scrollOffset() - (int)Math.signum(scrollY) * speed);
        return true;
        }

    }

    static Boolean keyPressed(StorageManagerGUIScreen screen, KeyEvent event) {
        int keyCode = event.key();
        if (screen.searchBar != null && screen.searchBar.isFocused() && screen.mc().options.keyInventory.matches(event)) {
        return true;
        } else if (screen.editingSection >= 0 && screen.titleEditBox != null && screen.titleEditBox.isFocused()) {
        if (keyCode == GLFW.GLFW_KEY_ENTER) {
        screen.confirmTitleEdit();
        return true;
        } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
        screen.cancelTitleEdit();
        return true;
        } else {
        return screen.titleEditBox.keyPressed(event);
        }
        } else if (screen.sectionMenuOpen && keyCode == GLFW.GLFW_KEY_ESCAPE) {
        screen.closeSectionMenu();
        return true;
        } else {
        return null;
        }

    }

    static Boolean charTyped(StorageManagerGUIScreen screen, CharacterEvent event) {
        if (screen.editingSection >= 0 && screen.titleEditBox != null && screen.titleEditBox.isFocused()) {
        return screen.titleEditBox.charTyped(event);
        }
        return null;
    }

}
