package net.interplay.simplestoragemanager.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.interplay.simplestoragemanager.network.TerminalRenamePayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.logic.TerminalTitleLogic;


import java.util.List;

import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen}. */
final class ScreenTitleEditing {
    private ScreenTitleEditing() { }

    static int measureTitleWidth(StorageManagerGUIScreen screen, String text) {
        List<net.minecraft.util.FormattedCharSequence> lines = screen.font().split(Component.literal(text), Integer.MAX_VALUE);
        if (lines.isEmpty()) return 0;
        return screen.font().width(lines.get(0));
    }

    static double animatedTitleOffset(StorageManagerGUIScreen screen, int sectionIndex, int maxScroll) {
        if (maxScroll <= 0) {
            screen.titleScrollAnimations.remove(sectionIndex);
            return 0.0;
        }
        TitleScrollAnimation animation = screen.titleScrollAnimations.computeIfAbsent(sectionIndex,
                ignored -> new TitleScrollAnimation());
        if (animation.startedAtTick < 0L) {
            animation.startedAtTick = screen.menu().world.getGameTime();
        }
        return TerminalTitleLogic.scrollOffset(screen.menu().world.getGameTime(), animation.startedAtTick,
                TerminalTitleLogic.directionTicks(), TerminalTitleLogic.pauseTicks(), maxScroll);
    }

    static void drawClippedTitle(StorageManagerGUIScreen screen, GuiGraphics graphics, Component label, int titleX, int titleY, double offset) {
        int boxTop = titleY - 1;
        graphics.enableScissor(titleX, boxTop, titleX + TerminalScreenLayout.TITLE_BOX_WIDTH,
                boxTop + screen.titleBoxHeight);
        try {
            graphics.drawString(screen.font(), label, titleX + (int) Math.round(offset), titleY, 0xFFFFFFFF, false);
        } finally {
            graphics.disableScissor();
        }
    }

    static void updateTitleEditBoxRect(StorageManagerGUIScreen screen, int sectionIndex) {
        if (screen.view.sections().isEmpty()) return;
        if (sectionIndex < 0 || sectionIndex >= screen.view.sections().size()) return;
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        for (ClientLayoutEntry entry : ScreenHover.layoutEntries(screen)) {
            if (entry.notice() != null) {
                cursor += screen.sectionHeight(entry.notice().slotCount());
                continue;
            }
            if (entry.sectionIndex() == sectionIndex) {
                screen.titleEditBox.setX(screen.left() + area.left() + 4);
                screen.titleEditBox.setY(screen.top() + cursor + 2);
                screen.titleEditBox.setWidth(TerminalScreenLayout.TITLE_BOX_WIDTH);
                screen.titleEditBox.setHeight(screen.titleBoxHeight);
                return;
            }
            TerminalViewPayload.Section section = entry.section();
            int slotY = cursor + 12;
            int bottom = slotY + Math.max(1, (section.slotCount() + 8) / 9) * SLOT_SIZE + 2;
            cursor = bottom + 4;
        }
    }

    static void startTitleEdit(StorageManagerGUIScreen screen, int sectionIndex) {
        if (screen.view.sections().isEmpty()) return;
        if (sectionIndex < 0 || sectionIndex >= screen.view.sections().size()) return;
        screen.editingSection = sectionIndex;
        screen.editingBackupName = screen.view.sections().get(sectionIndex).label().getString();
        if (screen.titleEditBox == null) return;
        screen.titleEditBox.setValue(screen.editingBackupName);
        screen.titleEditBox.setCursorPosition(screen.editingBackupName.length());
        screen.lastTitleClickSection = -1;
        screen.titleEditBox.setVisible(true);
        screen.setFocused(screen.titleEditBox);
    }

    static void confirmTitleEdit(StorageManagerGUIScreen screen) {
        if (screen.editingSection < 0) return;
        int sectionIndex = screen.editingSection;
        String newName = screen.titleEditBox == null ? screen.editingBackupName : screen.titleEditBox.getValue();
        if (newName == null) newName = "";
        screen.editingSection = -1;
        if (screen.titleEditBox != null) {
            screen.titleEditBox.setValue("");
            screen.titleEditBox.setVisible(false);
        }
        screen.setFocused(null);
        ScreenViewState.setSectionLabel(screen, sectionIndex, Component.literal(newName));
        PacketDistributor.sendToServer(new TerminalRenamePayload(sectionIndex, newName));
    }

    static void cancelTitleEdit(StorageManagerGUIScreen screen) {
        if (screen.editingSection < 0) return;
        int sectionIndex = screen.editingSection;
        screen.editingSection = -1;
        if (screen.titleEditBox != null) {
            screen.titleEditBox.setValue("");
            screen.titleEditBox.setVisible(false);
        }
        screen.setFocused(null);
        ScreenViewState.setSectionLabel(screen, sectionIndex, Component.literal(screen.editingBackupName));
    }

    static int titleSectionAt(StorageManagerGUIScreen screen, double mouseX, double mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        // Somente cliques dentro da área de conteúdo podem atingir caixas de título.
        // Impede que títulos escondidos fora do viewport bloqueiem cliques no resto da GUI
        // (ex.: inventário principal do player logo abaixo).
        if (!screen.isInside(area, mouseX, mouseY)) return -1;
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        for (ClientLayoutEntry entry : ScreenHover.layoutEntries(screen)) {
            if (entry.notice() != null) {
                cursor += screen.sectionHeight(entry.notice().slotCount());
                continue;
            }
            TerminalViewPayload.Section section = entry.section();
            int top = cursor;
            int slotY = top + 12;
            int bottom = slotY + Math.max(1, (section.slotCount() + 8) / 9) * SLOT_SIZE + 2;
            int titleX = screen.left() + area.left() + 4;
            int titleY = screen.top() + top + 2;
            // Ignore seções cujo título está completamente fora da área visível
            // (acima ou abaixo do viewport por causa do rolagem).
            if (titleY + screen.titleBoxHeight <= screen.top() + area.top()
                    || titleY >= screen.top() + area.bottom()) {
                cursor = bottom + 4;
                continue;
            }
            if (mouseX >= titleX && mouseX < titleX + TerminalScreenLayout.TITLE_BOX_WIDTH
                    && mouseY >= titleY && mouseY < titleY + screen.titleBoxHeight) {
                return entry.sectionIndex();
            }
            cursor = bottom + 4;
        }
        return -1;
    }

    static void handleTitleClick(StorageManagerGUIScreen screen, int sectionIndex, double mouseX, double mouseY, int button) {
        if (button != 0) return;
        if (ScreenSectionMenus.isFilterEditing(screen, sectionIndex)) return;
        long now = System.currentTimeMillis();
        boolean doubleClick = sectionIndex == screen.lastTitleClickSection
                && now - screen.lastTitleClickTime < 500L
                && Math.abs(mouseX - screen.lastTitleClickX) < 3.0
                && Math.abs(mouseY - screen.lastTitleClickY) < 3.0;
        screen.lastTitleClickSection = sectionIndex;
        screen.lastTitleClickTime = now;
        screen.lastTitleClickX = mouseX;
        screen.lastTitleClickY = mouseY;
        if (doubleClick) ScreenTitleEditing.startTitleEdit(screen, sectionIndex);
    }

}
