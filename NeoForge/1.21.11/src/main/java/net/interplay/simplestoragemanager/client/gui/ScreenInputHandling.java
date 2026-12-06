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
import net.minecraft.client.input.MouseButtonEvent;

/** Responsibilities extracted from {@link StorageManagerGUIScreen} (NeoForge 1.21.11 port). */
final class ScreenInputHandling {
    private ScreenInputHandling() { }

    static Boolean mouseClicked(StorageManagerGUIScreen screen, MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        boolean draggingScroller = screen.draggingScroller;
        int editingSection = screen.editingSection;
        long pendingOperationSequence = screen.pendingOperationSequence;
        final Player player = screen.player;
        EditBox searchBar = screen.searchBar;
        boolean sectionMenuOpen = screen.sectionMenuOpen;
        int sectionMenuSourceButton = screen.sectionMenuSourceButton;
        EditBox titleEditBox = screen.titleEditBox;
        TerminalScreenLayout.Variant variant = screen.variant;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
        net.minecraft.client.Minecraft minecraft = screen.mc();
if (sectionMenuOpen) {
            ScreenSectionMenus.handleSectionMenuClick(screen, mouseX, mouseY, button, sectionMenuSourceButton);
            return true;
        }
        if (!screen.isInside(variant.searchArea(), mouseX, mouseY) && searchBar != null && searchBar.isFocused()) {
            screen.setFocused(null);
        }
        if (screen.isInside(variant.searchArea(), mouseX, mouseY)) {
            if (button == 1 && searchBar != null) {
                searchBar.setValue("");
                screen.setFocused(searchBar);
                return true;
            }
            return null;
        }
        if (editingSection >= 0 && titleEditBox != null && titleEditBox.isFocused()) {
            boolean insideBox = mouseX >= titleEditBox.getX() && mouseX < titleEditBox.getX() + titleEditBox.getWidth()
                    && mouseY >= titleEditBox.getY() && mouseY < titleEditBox.getY() + titleEditBox.getHeight();
            if (insideBox) {
                return null;
            }
            ScreenTitleEditing.cancelTitleEdit(screen);
            return true;
        }
        if (screen.isPointInside(variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE, mouseX, mouseY)) {
            if (button == 0) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                ClientPacketDistributor.sendToServer(new TerminalLockTogglePayload());
            }
            return true;
        }
        if (screen.isPointInside(variant.cross(), TerminalScreenLayout.BUTTON_SIZE, mouseX, mouseY)) {
            if (button == 0) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            ClientPacketDistributor.sendToServer(new TerminalClearCraftingPayload());
            return true;
        }
        SectionButtonHit sectionButton = ScreenSectionMenus.sectionButtonHit(screen, mouseX, mouseY);
        if (sectionButton != null) {
            int sourceSection = sectionButton.section();
            if (button == 1) {
                // Clique direito abre o menu dropdown (Tipo de Filtro ou Organizar por).
                ScreenSectionMenus.openSectionMenu(screen, sectionButton.kind(), sourceSection, mouseX, mouseY);
            } else if (sectionButton.kind() == SECTION_BUTTON_FILTER) {
                // Clique esquerdo no botÃ£o de filtro alterna o modo de ediÃ§Ã£o daquele inventÃ¡rio.
                ScreenSectionMenus.toggleFilterEditMode(screen, sourceSection);
            } else if (sectionButton.kind() == SECTION_BUTTON_ORGANIZE) {
                // Clique esquerdo no botÃ£o de organizaÃ§Ã£o executa a auto-organizaÃ§Ã£o naquele inventÃ¡rio,
                // usando a opÃ§Ã£o atualmente selecionada no menu dropdown.
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                int option = ScreenSectionMenus.sectionMenuSelectedOrganizeFor(screen, sourceSection);
                ClientPacketDistributor.sendToServer(new TerminalOrganizePayload(sourceSection, option));
            }
            ScreenSectionMenus.handleSectionButtonClick(screen, button);
            return true;
        }
        int clickedTitleSection = ScreenTitleEditing.titleSectionAt(screen, mouseX, mouseY);
        if (clickedTitleSection >= 0) {
            ScreenTitleEditing.handleTitleClick(screen, clickedTitleSection, mouseX, mouseY, button);
            return true;
        }
        if (ScreenHover.clickNotice(screen, mouseX, mouseY)) return true;
        RemoteHit remoteHit = ScreenHover.remoteHitAt(screen, mouseX, mouseY);
        if (remoteHit != null && ScreenSectionMenus.isFilterEditing(screen, remoteHit.section())) {
            // Enquanto edita o filtro, cliques na Ã¡rea da seÃ§Ã£o afetam apenas os slots do filtro.
            ScreenSectionMenus.handleFilterSlotClick(screen, remoteHit.section(), remoteHit.slot(), button);
            return true;
        }
        if (remoteHit != null) {
            if (!screen.view.canMutateInventories()) return true;
            if (isCreativePickButton(screen, button)) {
                if (!menu.getCarried().isEmpty()) {
                    ScreenDragPreview.beginRemoteDrag(screen, remoteHit, button, false, true);
                    return true;
                }
                if (!remoteHit.stack().isEmpty()) {
                    ClientPacketDistributor.sendToServer(new TerminalStorageClickPayload(remoteHit.section(),
                            remoteHit.slot(), 2, false));
                }
                return true;
            }
            if (button != 0 && button != 1) return true;
            int remoteButton = button == 1 ? 1 : 0;
            boolean shiftRemoval = button == 0 && minecraft.hasShiftDown() && menu.getCarried().isEmpty();
            if (shiftRemoval || (!minecraft.hasShiftDown() && !menu.getCarried().isEmpty())
                    || (button == 0 && !menu.getCarried().isEmpty())) {
                ScreenDragPreview.beginRemoteDrag(screen, remoteHit, button, shiftRemoval, false);
                return true;
            }
            ClientPacketDistributor.sendToServer(new TerminalStorageClickPayload(remoteHit.section(), remoteHit.slot(),
                    remoteButton, shiftRemoval));
            return true;
        }
        Slot staticSlot = ScreenHover.staticSlotAt(screen, mouseX, mouseY);
        if (staticSlot != null) {
            if (menu.isTerminalSlot(staticSlot.index)) return true;
            if (isCreativePickButton(screen, button)) {
                if (menu.getCarried().isEmpty()) {
                    if (staticSlot.index < menu.upgradeStart || staticSlot.index >= menu.upgradeStart + 3
                            && staticSlot.index != menu.craftingResultIndex) {
                        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, staticSlot.index, button,
                                net.minecraft.world.inventory.ClickType.CLONE, player);
                    }
                } else if (menu.canDragTo(staticSlot)) {
                    ScreenDragPreview.beginStaticDrag(screen, staticSlot, button, false, true);
                }
                return true;
            }
            if (button != 0 && button != 1) return true;
            if (button == 0 && minecraft.hasShiftDown() && menu.getCarried().isEmpty()) {
                if (!screen.view.canMutateInventories()) return true;
                ScreenDragPreview.beginStaticDrag(screen, staticSlot, button, true, false);
                return true;
            }
            if (!minecraft.hasShiftDown() && !menu.getCarried().isEmpty() && menu.canDragTo(staticSlot)) {
                ScreenDragPreview.beginStaticDrag(screen, staticSlot, button, false, false);
                return true;
            }
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId, staticSlot.index,
                    button == 1 ? 1 : 0,
                    minecraft.hasShiftDown() && button == 0 ? net.minecraft.world.inventory.ClickType.QUICK_MOVE
                            : net.minecraft.world.inventory.ClickType.PICKUP,
                    player);
            return true;
        }
        if (editingSection >= 0) return true;
        if (screen.isInside(variant.scrollTrack(), mouseX, mouseY)) {
            screen.draggingScroller = screen.view.maxScroll() > 0;
            updateScroll(screen, mouseY);
            return true;
        }
        return null;
    }

    static boolean isCreativePickButton(StorageManagerGUIScreen screen, int button) {
        final Player player = screen.player;
        net.minecraft.client.Minecraft minecraft = screen.mc();
return player.getAbilities().instabuild
                && minecraft.options.keyPickItem.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    static Boolean mouseDragged(StorageManagerGUIScreen screen, MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        boolean draggingScroller = screen.draggingScroller;
        final Set<Integer> filterEditSections = screen.filterEditSections;
        int itemDragButton = screen.itemDragButton;
        boolean itemDragCreative = screen.itemDragCreative;
        boolean itemDragMoved = screen.itemDragMoved;
        boolean itemDragShift = screen.itemDragShift;
        int itemDragStartSlot = screen.itemDragStartSlot;
        final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = screen.remoteDragTargets;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
if (!filterEditSections.isEmpty() && button == 0 && menu.getCarried().isEmpty()) {
            RemoteHit hit = ScreenHover.remoteHitAt(screen, mouseX, mouseY);
            if (hit != null && ScreenSectionMenus.isFilterEditing(screen, hit.section())) {
                ScreenSectionMenus.clearFilterSlot(screen, hit.section(), hit.slot());
                return true;
            }
        }
        if (itemDragButton >= 0 && button == itemDragButton) {
            if (!itemDragMoved && !itemDragShift && !itemDragCreative && !menu.getCarried().isEmpty()) {
                // A manual drag without shift may only start inside the origin inventory of the
                // cursor stack or in a slot of the player's own inventory; an invalid start cancels
                // the operation before execution.
                if (itemDragStartSlot < 0) {
                    if (!remoteDragTargets.isEmpty()) {
                        TerminalStorageClickPayload.SlotTarget startTarget =
                                remoteDragTargets.get(0);
                        RemoteHit startHit = new RemoteHit(startTarget.section(), startTarget.slot(),
                                ItemStack.EMPTY);
                        if (!ScreenDragPreview.isManualDragStartAllowed(screen, menu.getCarried(),
                                ScreenDragPreview.isRemoteDragStartInOrigin(screen, startHit), false)) {
                            ScreenDragPreview.clearItemDragState(screen);
                            return true;
                        }
                    }
                } else if (!ScreenDragPreview.isManualDragStartAllowed(screen, menu.getCarried(), false,
                        ScreenDragPreview.isPlayerInventoryDragStartSlot(screen, itemDragStartSlot) || ScreenDragPreview.isCraftingDragStartSlot(screen, itemDragStartSlot))) {
                    ScreenDragPreview.clearItemDragState(screen);
                    return true;
                }
            }
            ScreenDragPreview.addStaticDragTarget(screen, ScreenHover.staticSlotAt(screen, mouseX, mouseY));
            if (itemDragButton < 0) return true;
            ScreenDragPreview.addRemoteDragTarget(screen, ScreenHover.remoteHitAt(screen, mouseX, mouseY));
            return true;
        }
        if (draggingScroller) {
            updateScroll(screen, mouseY);
            return true;
        }
        return null;
    }

    static Boolean mouseReleased(StorageManagerGUIScreen screen, MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        boolean draggingScroller = screen.draggingScroller;
        int itemDragButton = screen.itemDragButton;
if (itemDragButton >= 0 && button == itemDragButton) {
            ScreenDragPreview.addStaticDragTarget(screen, ScreenHover.staticSlotAt(screen, mouseX, mouseY));
            if (itemDragButton < 0) return true;
            ScreenDragPreview.addRemoteDragTarget(screen, ScreenHover.remoteHitAt(screen, mouseX, mouseY));
            if (itemDragButton < 0) return true;
            ScreenDragPreview.finishItemDrag(screen);
            return true;
        }
        if (draggingScroller) {
            screen.draggingScroller = false;
            return true;
        }
        return null;
    }

    static void updateScroll(StorageManagerGUIScreen screen, double mouseY) {
        int editingSection = screen.editingSection;
        TerminalScreenLayout.Variant variant = screen.variant;
        int topPos = screen.top();
if (editingSection >= 0) return;
        int travel = variant.scrollTrack().height() - 15;
        if (travel <= 0 || screen.view.maxScroll() <= 0) return;
        int next = (int) (((mouseY - topPos - variant.scrollTrack().top() - 7.5D) / travel) * screen.view.maxScroll());
        next = Math.max(0, Math.min(screen.view.maxScroll(), next));
        screen.requestView(next);
    }

    static Boolean mouseScrolled(StorageManagerGUIScreen screen, double mouseX, double mouseY, double scrollX, double scrollY) {
        int editingSection = screen.editingSection;
        TerminalScreenLayout.Variant variant = screen.variant;
if (editingSection >= 0) return true;
        if (screen.isInside(variant.contentArea(), mouseX, mouseY) || screen.isInside(variant.scrollTrack(), mouseX, mouseY)) {
            int speed = SimplestoragemanagerConfig.SCROLL_SPEED.get();
            screen.requestView(screen.view.scrollOffset() - (int) Math.signum(scrollY) * speed);
            return true;
        }
        return null;
    }

    static Boolean keyPressed(StorageManagerGUIScreen screen, net.minecraft.client.input.KeyEvent event) {
        int editingSection = screen.editingSection;
        EditBox searchBar = screen.searchBar;
        boolean sectionMenuOpen = screen.sectionMenuOpen;
        EditBox titleEditBox = screen.titleEditBox;
        net.minecraft.client.Minecraft minecraft = screen.mc();
        int keyCode = event.key();
if (searchBar != null && searchBar.isFocused()
                && minecraft.options.keyInventory.matches(event)) {
            return true;
        }
        if (editingSection >= 0 && titleEditBox != null && titleEditBox.isFocused()) {
            if (keyCode == InputConstants.KEY_RETURN) {
                ScreenTitleEditing.confirmTitleEdit(screen);
                return true;
            }
            if (keyCode == InputConstants.KEY_ESCAPE) {
                ScreenTitleEditing.cancelTitleEdit(screen);
                return true;
            }
            return titleEditBox.keyPressed(event);
        }
        if (sectionMenuOpen && keyCode == InputConstants.KEY_ESCAPE) {
            ScreenSectionMenus.closeSectionMenu(screen);
            return true;
        }
        return null;
    }

    static Boolean charTyped(StorageManagerGUIScreen screen, net.minecraft.client.input.CharacterEvent event) {
        int editingSection = screen.editingSection;
        EditBox titleEditBox = screen.titleEditBox;
        String text = event.codepointAsString();
        char first = text.isEmpty() ? '\0' : text.charAt(0);
if (editingSection >= 0 && titleEditBox != null && titleEditBox.isFocused()) {
            return titleEditBox.charTyped(event);
        }
        return null;
    }

}

