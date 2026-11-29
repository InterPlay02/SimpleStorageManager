package net.interplay.simplestoragemanager.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.interplay.simplestoragemanager.config.SimplestoragemanagerConfig;
import net.interplay.simplestoragemanager.network.ModMessages;
import net.interplay.simplestoragemanager.network.TerminalClearCraftingPayload;
import net.interplay.simplestoragemanager.network.TerminalLockTogglePayload;
import net.interplay.simplestoragemanager.network.TerminalOrganizePayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;

/** Mouse/keyboard entry points. A null return means "let the vanilla screen handle it". */
final class ScreenInputHandling {
    private ScreenInputHandling() {
    }

    static Boolean mouseClicked(StorageManagerGUIScreen screen, double mouseX, double mouseY, int button) {
        if (screen.sectionMenuOpen) {
            return ScreenSectionMenus.handleSectionMenuClick(screen, mouseX, mouseY, button,
                    screen.sectionMenuSourceButton);
        }
        if (!screen.isInside(screen.variant.searchArea(), mouseX, mouseY)
                && screen.searchBar != null && screen.searchBar.isFocused()) {
            screen.setFocused(null);
        }
        if (screen.isInside(screen.variant.searchArea(), mouseX, mouseY)) {
            if (button == 1 && screen.searchBar != null) {
                screen.searchBar.setValue("");
                screen.setFocused(screen.searchBar);
                return true;
            }
            return null;
        }
        if (screen.editingSection >= 0 && screen.titleEditBox != null && screen.titleEditBox.isFocused()) {
            boolean insideBox = mouseX >= screen.titleEditBox.getX()
                    && mouseX < screen.titleEditBox.getX() + screen.titleEditBox.getWidth()
                    && mouseY >= screen.titleEditBox.getY()
                    && mouseY < screen.titleEditBox.getY() + screen.titleEditBox.getHeight();
            if (insideBox) return null;
            ScreenTitleEditing.cancelTitleEdit(screen);
            return true;
        }
        if (screen.pendingOperationSequence > 0 && button == 0 && Screen.hasShiftDown()) return true;
        if (screen.isPointInside(screen.variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE,
                mouseX, mouseY)) {
            if (button == 0) {
                screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                ModMessages.sendToServer(new TerminalLockTogglePayload());
            }
            return true;
        }
        if (screen.isPointInside(screen.variant.cross(), TerminalScreenLayout.BUTTON_SIZE, mouseX, mouseY)) {
            if (button == 0) {
                screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            ModMessages.sendToServer(new TerminalClearCraftingPayload());
            return true;
        }
        StorageManagerGUIScreen.SectionButtonHit sectionButton =
                ScreenSectionMenus.sectionButtonHit(screen, mouseX, mouseY);
        if (sectionButton != null) {
            int sourceSection = sectionButton.section();
            if (button == 1) {
                // Clique direito abre o menu dropdown (Tipo de Filtro ou Organizar por).
                ScreenSectionMenus.openSectionMenu(screen, sectionButton.kind(), sourceSection, mouseX, mouseY);
            } else if (sectionButton.kind() == StorageManagerGUIScreen.SECTION_BUTTON_FILTER) {
                // Clique esquerdo no botão de filtro alterna o modo de edição daquele inventário.
                ScreenSectionMenus.toggleFilterEditMode(screen, sourceSection);
            } else if (sectionButton.kind() == StorageManagerGUIScreen.SECTION_BUTTON_ORGANIZE) {
                // Clique esquerdo no botão de organização executa a auto-organização naquele inventário,
                // usando a opção atualmente selecionada no menu dropdown.
                screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                int option = ScreenSectionMenus.sectionMenuSelectedOrganizeFor(screen, sourceSection);
                ModMessages.sendToServer(new TerminalOrganizePayload(sourceSection, option));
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
        StorageManagerGUIScreen.RemoteHit remoteHit = ScreenHover.remoteHitAt(screen, mouseX, mouseY);
        if (remoteHit != null && ScreenSectionMenus.isFilterEditing(screen, remoteHit.section())) {
            // Enquanto edita o filtro, cliques na área da seção afetam apenas os slots do filtro.
            ScreenSectionMenus.handleFilterSlotClick(screen, remoteHit.section(), remoteHit.slot(), button);
            return true;
        }
        if (remoteHit != null) {
            if (!screen.view.canMutateInventories()) return true;
            if (isCreativePickButton(screen, button)) {
                if (!screen.menu().getCarried().isEmpty()) {
                    ScreenDragPreview.beginRemoteDrag(screen, remoteHit, button, false, true);
                    return true;
                }
                if (!remoteHit.stack().isEmpty()) {
                    ModMessages.sendToServer(new TerminalStorageClickPayload(remoteHit.section(),
                            remoteHit.slot(), 2, false));
                }
                return true;
            }
            if (button != 0 && button != 1) return true;
            int remoteButton = button == 1 ? 1 : 0;
            boolean shiftRemoval = button == 0 && Screen.hasShiftDown() && screen.menu().getCarried().isEmpty();
            if (shiftRemoval || (!Screen.hasShiftDown() && !screen.menu().getCarried().isEmpty())
                    || (button == 0 && !screen.menu().getCarried().isEmpty())) {
                ScreenDragPreview.beginRemoteDrag(screen, remoteHit, button, shiftRemoval, false);
                return true;
            }
            ModMessages.sendToServer(new TerminalStorageClickPayload(remoteHit.section(), remoteHit.slot(),
                    remoteButton, shiftRemoval));
            return true;
        }
        Slot staticSlot = ScreenHover.staticSlotAt(screen, mouseX, mouseY);
        if (staticSlot != null) {
            if (screen.menu().isTerminalSlot(staticSlot.index)) return true;
            if (isCreativePickButton(screen, button)) {
                if (screen.menu().getCarried().isEmpty()) {
                    if (staticSlot.index < screen.menu().upgradeStart || staticSlot.index >= screen.menu().upgradeStart + 3
                            && staticSlot.index != screen.menu().craftingResultIndex) {
                        screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, staticSlot.index,
                                button, ClickType.CLONE, screen.player);
                    }
                } else if (screen.menu().canDragTo(staticSlot)) {
                    ScreenDragPreview.beginStaticDrag(screen, staticSlot, button, false, true);
                }
                return true;
            }
            if (button != 0 && button != 1) return true;
            if (button == 0 && Screen.hasShiftDown() && screen.menu().getCarried().isEmpty()) {
                if (!screen.view.canMutateInventories()) return true;
                ScreenDragPreview.beginStaticDrag(screen, staticSlot, button, true, false);
                return true;
            }
            if (!Screen.hasShiftDown() && !screen.menu().getCarried().isEmpty()
                    && screen.menu().canDragTo(staticSlot)) {
                ScreenDragPreview.beginStaticDrag(screen, staticSlot, button, false, false);
                return true;
            }
            screen.mc().gameMode.handleInventoryMouseClick(screen.menu().containerId, staticSlot.index,
                    button == 1 ? 1 : 0,
                    Screen.hasShiftDown() && button == 0 ? ClickType.QUICK_MOVE
                            : ClickType.PICKUP,
                    screen.player);
            return true;
        }
        if (screen.editingSection >= 0) return true;
        if (screen.isInside(screen.variant.scrollTrack(), mouseX, mouseY)) {
            screen.draggingScroller = screen.view.maxScroll() > 0;
            updateScroll(screen, mouseY);
            return true;
        }
        return null;
    }

    static boolean isCreativePickButton(StorageManagerGUIScreen screen, int button) {
        return screen.player.getAbilities().instabuild
                && screen.mc().options.keyPickItem.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    static Boolean mouseDragged(StorageManagerGUIScreen screen, double mouseX, double mouseY,
                                int button, double dragX, double dragY) {
        if (!screen.filterEditSections.isEmpty() && button == 0 && screen.menu().getCarried().isEmpty()) {
            StorageManagerGUIScreen.RemoteHit hit = ScreenHover.remoteHitAt(screen, mouseX, mouseY);
            if (hit != null && ScreenSectionMenus.isFilterEditing(screen, hit.section())) {
                ScreenSectionMenus.clearFilterSlot(screen, hit.section(), hit.slot());
                return true;
            }
        }
        if (screen.itemDragButton >= 0 && button == screen.itemDragButton) {
            if (!screen.itemDragMoved && !screen.itemDragShift && !screen.itemDragCreative
                    && !screen.menu().getCarried().isEmpty()) {
                // A manual drag without shift may only start inside the origin inventory of the
                // cursor stack or in a slot of the player's own inventory; an invalid start cancels
                // the operation before execution.
                if (screen.itemDragStartSlot < 0) {
                    if (!screen.remoteDragTargets.isEmpty()) {
                        TerminalStorageClickPayload.SlotTarget startTarget = screen.remoteDragTargets.get(0);
                        StorageManagerGUIScreen.RemoteHit startHit = new StorageManagerGUIScreen.RemoteHit(
                                startTarget.section(), startTarget.slot(), ItemStack.EMPTY);
                        if (!ScreenDragPreview.isManualDragStartAllowed(screen, screen.menu().getCarried(),
                                ScreenDragPreview.isRemoteDragStartInOrigin(screen, startHit), false)) {
                            ScreenDragPreview.clearItemDragState(screen);
                            return true;
                        }
                    }
                } else if (!ScreenDragPreview.isManualDragStartAllowed(screen, screen.menu().getCarried(), false,
                        ScreenDragPreview.isPlayerInventoryDragStartSlot(screen, screen.itemDragStartSlot)
                                || ScreenDragPreview.isCraftingDragStartSlot(screen, screen.itemDragStartSlot))) {
                    ScreenDragPreview.clearItemDragState(screen);
                    return true;
                }
            }
            ScreenDragPreview.addStaticDragTarget(screen, ScreenHover.staticSlotAt(screen, mouseX, mouseY));
            if (screen.itemDragButton < 0) return true;
            ScreenDragPreview.addRemoteDragTarget(screen, ScreenHover.remoteHitAt(screen, mouseX, mouseY));
            return true;
        }
        if (screen.draggingScroller) {
            updateScroll(screen, mouseY);
            return true;
        }
        return null;
    }

    static Boolean mouseReleased(StorageManagerGUIScreen screen, double mouseX, double mouseY, int button) {
        if (screen.itemDragButton >= 0 && button == screen.itemDragButton) {
            ScreenDragPreview.addStaticDragTarget(screen, ScreenHover.staticSlotAt(screen, mouseX, mouseY));
            if (screen.itemDragButton < 0) return true;
            ScreenDragPreview.addRemoteDragTarget(screen, ScreenHover.remoteHitAt(screen, mouseX, mouseY));
            if (screen.itemDragButton < 0) return true;
            ScreenDragPreview.finishItemDrag(screen);
            return true;
        }
        if (screen.draggingScroller) {
            screen.draggingScroller = false;
            return true;
        }
        return null;
    }

    static void updateScroll(StorageManagerGUIScreen screen, double mouseY) {
        if (screen.editingSection >= 0) return;
        int travel = screen.variant.scrollTrack().height() - 15;
        if (travel <= 0 || screen.view.maxScroll() <= 0) return;
        int next = (int) (((mouseY - screen.top() - screen.variant.scrollTrack().top() - 7.5D) / travel)
                * screen.view.maxScroll());
        next = Math.max(0, Math.min(screen.view.maxScroll(), next));
        screen.requestView(next);
    }

    static Boolean mouseScrolled(StorageManagerGUIScreen screen, double mouseX, double mouseY,
                                 double scrollY) {
        if (screen.editingSection >= 0) return true;
        if (screen.isInside(screen.variant.contentArea(), mouseX, mouseY)
                || screen.isInside(screen.variant.scrollTrack(), mouseX, mouseY)) {
            int speed = SimplestoragemanagerConfig.SCROLL_SPEED.get();
            screen.requestView(screen.view.scrollOffset() - (int) Math.signum(scrollY) * speed);
            return true;
        }
        return null;
    }

    static Boolean keyPressed(StorageManagerGUIScreen screen, int keyCode, int scanCode, int modifiers) {
        if (screen.searchBar != null && screen.searchBar.isFocused()
                && screen.mc().options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }
        if (screen.editingSection >= 0 && screen.titleEditBox != null && screen.titleEditBox.isFocused()) {
            if (keyCode == InputConstants.KEY_RETURN) {
                ScreenTitleEditing.confirmTitleEdit(screen);
                return true;
            }
            if (keyCode == InputConstants.KEY_ESCAPE) {
                ScreenTitleEditing.cancelTitleEdit(screen);
                return true;
            }
            return screen.titleEditBox.keyPressed(keyCode, scanCode, modifiers);
        }
        if (screen.sectionMenuOpen && keyCode == InputConstants.KEY_ESCAPE) {
            ScreenSectionMenus.closeSectionMenu(screen);
            return true;
        }
        return null;
    }

    static Boolean charTyped(StorageManagerGUIScreen screen, char codePoint, int modifiers) {
        if (screen.editingSection >= 0 && screen.titleEditBox != null && screen.titleEditBox.isFocused()) {
            return screen.titleEditBox.charTyped(codePoint, modifiers);
        }
        return null;
    }
}
