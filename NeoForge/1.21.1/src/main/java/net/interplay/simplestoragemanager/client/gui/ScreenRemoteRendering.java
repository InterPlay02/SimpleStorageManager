package net.interplay.simplestoragemanager.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.logic.TerminalTitleLogic;


import java.util.List;

import static net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen.*;

/** Responsibilities extracted from {@link StorageManagerGUIScreen}. */
final class ScreenRemoteRendering {
    private ScreenRemoteRendering() { }

    static void renderBg(StorageManagerGUIScreen screen, GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1, 1, 1, 1);
        graphics.blit(screen.variant == TerminalScreenLayout.BIG ? BIG_TEXTURE : SMALL_TEXTURE,
                screen.left(), screen.top(), 0, 0, screen.imageW(), screen.imageH(), screen.imageW(), screen.imageH());

        ScreenRemoteRendering.renderPlayer(screen, graphics, mouseX, mouseY);
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        int clipLeft = screen.left() + area.left();
        int clipTop = screen.top() + area.top();
        int clipRight = screen.left() + area.right() + 1;
        int clipBottom = screen.top() + area.bottom() + 1;
        graphics.enableScissor(clipLeft, clipTop, clipRight, clipBottom);
        ScreenRemoteRendering.drawRemoteSections(screen, graphics, mouseX, mouseY);
        graphics.disableScissor();

        boolean enabled = screen.view.maxScroll() > 0 && !screen.view.sections().isEmpty();
        ResourceLocation scroller = enabled ? SCROLLER_TEXTURE : SCROLLER_DISABLED_TEXTURE;
        int travel = screen.variant.scrollTrack().height() - 15;
        int scrollerY = screen.variant.scrollTrack().top();
        if (enabled && screen.view.maxScroll() > 0) {
            scrollerY += (int) ((double) screen.view.scrollOffset() / screen.view.maxScroll() * travel);
        }
        graphics.blit(scroller, screen.left() + screen.variant.scrollTrack().left(), screen.top() + scrollerY,
                0, 0, 12, 15, 12, 15);
        ScreenRemoteRendering.renderStaticItems(screen, graphics);
        ScreenRemoteRendering.renderCrafting(screen, graphics);
        ResourceLocation cross = screen.isPointInside(screen.variant.cross(), TerminalScreenLayout.BUTTON_SIZE, mouseX, mouseY)
                ? CROSS_HIGHLIGHTED_TEXTURE : CROSS_TEXTURE;
        graphics.blit(cross, screen.left() + screen.variant.cross().x(), screen.top() + screen.variant.cross().y(),
                0, 0, TerminalScreenLayout.BUTTON_SIZE, TerminalScreenLayout.BUTTON_SIZE,
                TerminalScreenLayout.BUTTON_SIZE, TerminalScreenLayout.BUTTON_SIZE);
        boolean lockHovered = screen.isPointInside(screen.variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE,
                mouseX, mouseY);
        ResourceLocation lockTexture = screen.view.locked()
                ? (lockHovered ? LOCKED_HIGHLIGHTED_TEXTURE : LOCKED_TEXTURE)
                : (lockHovered ? UNLOCKED_HIGHLIGHTED_TEXTURE : UNLOCKED_TEXTURE);
        graphics.blit(lockTexture, screen.left() + screen.variant.lockButton().x(), screen.top() + screen.variant.lockButton().y(),
                TerminalScreenLayout.LOCK_BUTTON_SIZE, TerminalScreenLayout.LOCK_BUTTON_SIZE,
                0, 0, 20, 20, 20, 20);
    }

    static void renderPlayer(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics,
                screen.left() + screen.variant.playerPortrait().left(), screen.top() + screen.variant.playerPortrait().top(),
                screen.left() + screen.variant.playerPortrait().right(), screen.top() + screen.variant.playerPortrait().bottom(),
                30, 0.0625F, mouseX, mouseY, screen.player);
    }

    static void drawRemoteSections(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        int viewportTop = area.top();
        int viewportBottom = area.bottom();
        screen.hoveredRemote = null;
        screen.hoveredUnavailableIcon = false;
        screen.hoveredNoticeDismiss = false;
        screen.hoveredOrganizeSection = -1;
        screen.hoveredFilterSection = -1;
        for (ClientLayoutEntry entry : ScreenHover.layoutEntries(screen)) {
            if (entry.notice() != null) {
                int bottom = cursor + screen.sectionHeight(entry.notice().slotCount()) - 4;
                if (bottom > viewportTop && cursor < viewportBottom) {
                    ScreenRemoteRendering.drawReplacementNotice(screen, graphics, entry.notice(), area.left(), cursor, area.right(), bottom,
                            mouseX, mouseY);
                }
                cursor = bottom + 4;
                continue;
            }
            int index = entry.sectionIndex();
            TerminalViewPayload.Section section = entry.section();
            int rows = Math.max(1, (section.slotCount() + 8) / 9);
            int top = cursor;
            int slotY = top + 12;
            int bottom = slotY + rows * SLOT_SIZE + 2;
            if (bottom <= viewportTop || top >= viewportBottom) {
                // Etapa 3: section completely outside the visible content area -> visual culling.
                cursor = bottom + 4;
                continue;
            }
            boolean unavailable = section.connectionStatus() != ConnectionStatus.AVAILABLE;
            ScreenRemoteRendering.drawDottedFrame(screen, graphics, area.left(), top, area.right(), bottom,
                    unavailable ? 0xFFFF9B45 : 0xFFD0D0D0);
            boolean filterEditing = ScreenSectionMenus.isFilterEditing(screen, index);
            if (filterEditing) {
                // O título fica travado como "Editor de Filtro de Itens" enquanto edita o filtro.
                ScreenTitleEditing.drawClippedTitle(screen, graphics,
                        Component.translatable("gui.simplestoragemanager.storage_manager_gui.filter_editor_title"),
                        screen.left() + area.left() + 4, screen.top() + top + 2, 0.0);
            } else if (screen.editingSection == index) {
                ScreenTitleEditing.updateTitleEditBoxRect(screen, index);
            } else {
                String titleText = section.label().getString();
                int textWidth = ScreenTitleEditing.measureTitleWidth(screen, titleText);
                int maxScroll = TerminalTitleLogic.scrollRange(textWidth, TerminalScreenLayout.TITLE_BOX_WIDTH);
                double offset = ScreenTitleEditing.animatedTitleOffset(screen, index, maxScroll);
                int titleX = screen.left() + area.left() + 4;
                int titleY = screen.top() + top + 2;
                ScreenTitleEditing.drawClippedTitle(screen, graphics, section.label(), titleX, titleY, offset);
            }

            for (int slot = 0; slot < section.slotCount(); slot++) {
                int x = area.left() + (slot % 9) * SLOT_SIZE;
                int y = slotY + (slot / 9) * SLOT_SIZE;
                if (y + SLOT_SIZE > viewportTop && y < viewportBottom) {
                    graphics.blit(SLOT_TEXTURE, screen.left() + x, screen.top() + y, 0, 0, 18, 18, 18, 18);
                    ItemStack stack;
                    if (filterEditing) {
                        stack = ScreenSectionMenus.filterSlotStack(screen, index, slot);
                    } else {
                        stack = screen.visualRemotePreviewItems.getOrDefault(screen.key(index, slot),
                                screen.remoteItems.getOrDefault(screen.key(index, slot), ItemStack.EMPTY));
                    }
                    if (!stack.isEmpty()) {
                        int itemX = screen.left() + x + TerminalScreenLayout.ITEM_OFFSET;
                        int itemY = screen.top() + y + TerminalScreenLayout.ITEM_OFFSET;
                        graphics.renderItem(stack, itemX, itemY);
                        ScreenRemoteRendering.renderItemDecorations(screen, graphics, stack, itemX, itemY);
                    }
                    if (screen.isInside(area, mouseX, mouseY)
                            && mouseX >= screen.left() + x && mouseX < screen.left() + x + 18
                            && mouseY >= screen.top() + y && mouseY < screen.top() + y + 18) {
                        screen.hoveredRemote = new RemoteHit(index, slot, stack);
                    }
                }
            }
            if (unavailable) {
                ScreenRemoteRendering.drawUnavailable(screen, graphics, section, area.left(), top, area.right(), bottom, mouseX, mouseY);
            }

            if (!unavailable && !section.searchResults() && screen.view.advanced()) {
                // Render section buttons (Organize and Filter) on the same height as the title,
                // at the top-right of the section, 2px from the main area's right edge.
                // Hidden entirely (and not clickable) when the inventory is unavailable
                // or the terminal is in basic mode.
                int[] rects = ScreenSectionMenus.sectionButtonRects(screen, top);
                int filterButtonLeft = rects[0], filterButtonRight = rects[1];
                int organizeButtonLeft = rects[2], organizeButtonRight = rects[3], buttonY = rects[4];

                boolean organizeHovered = mouseX >= organizeButtonLeft && mouseX < organizeButtonRight
                        && mouseY >= buttonY && mouseY < buttonY + SECTION_BUTTON_SIZE;
                boolean filterHovered = mouseX >= filterButtonLeft && mouseX < filterButtonRight
                        && mouseY >= buttonY && mouseY < buttonY + SECTION_BUTTON_SIZE;

                if (organizeHovered) screen.hoveredOrganizeSection = index;
                if (filterHovered) screen.hoveredFilterSection = index;

                // Scale the whole 18x18 source texture to 10x10 (same pattern as the lock/alert buttons).
                graphics.blit(ORGANIZER_TEXTURE, organizeButtonLeft, buttonY,
                        SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE, 0, 0, 18, 18, 18, 18);
                graphics.blit(FILTER_TEXTURE, filterButtonLeft, buttonY,
                        SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE, 0, 0, 18, 18, 18, 18);
            }
            cursor = bottom + 4;
        }
        if (screen.view.sections().isEmpty() && screen.view.notices().isEmpty()) {
            Component message = Component.translatable("screen.simplestoragemanager.no_inventories");
            List<net.minecraft.util.FormattedCharSequence> lines = screen.font().split(message, Math.max(1, area.width() - 12));
            int lineHeight = screen.font().lineHeight;
            int firstY = area.top() + Math.max(0, (area.height() - lines.size() * lineHeight) / 2);
            int centerX = screen.left() + (area.left() + area.right()) / 2;
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawCenteredString(screen.font(), lines.get(i), centerX, screen.top() + firstY + i * lineHeight, 0xFFD0D0D0);
            }
        }
    }

    static void drawUnavailable(StorageManagerGUIScreen screen, GuiGraphics graphics, TerminalViewPayload.Section section,
                                 int left, int top, int right, int bottom, int mouseX, int mouseY) {
        int sectionWidth = right - left + 1;
        int sectionHeight = bottom - top + 1;
        int background = 0xE015120F;
        graphics.fill(screen.left() + left, screen.top() + top, screen.left() + right + 1, screen.top() + bottom + 1, background);
        graphics.enableScissor(screen.left() + left, screen.top() + top, screen.left() + right + 1, screen.top() + bottom + 1);
        for (int stripe = -sectionHeight / 3; stripe < sectionWidth; stripe += 10) {
            for (int y = top; y <= bottom; y += 3) {
                int x = left + stripe + (y - top) / 3;
                graphics.fill(screen.left() + x, screen.top() + y, screen.left() + x + 3,
                        screen.top() + Math.min(y + 3, bottom + 1), 0xFFFF9B45);
            }
        }
        graphics.disableScissor();

        String key = switch (section.connectionStatus()) {
            case BLOCK_REMOVED -> "screen.simplestoragemanager.connection_lost";
            case CHUNK_UNLOADED -> "screen.simplestoragemanager.chunk_unloaded";
            case DIMENSION_MISSING -> "screen.simplestoragemanager.dimension_missing";
            case BASIC_UNAVAILABLE -> "screen.simplestoragemanager.connection_lost";
            case AVAILABLE -> "screen.simplestoragemanager.connection_lost";
        };
        Component message = Component.translatable(key, section.coordinate());
        int maxWidth = Math.max(1, right - left - 12);
        List<net.minecraft.util.FormattedCharSequence> lines = screen.font().split(message, maxWidth);
        int lineHeight = 9;
        int firstY = top + Math.max(0, ((bottom - top + 1) - lines.size() * lineHeight) / 2);
        int textWidth = 0;
        for (net.minecraft.util.FormattedCharSequence line : lines) {
            textWidth = Math.max(textWidth, screen.font().width(line));
        }
        int textLeft = left + (sectionWidth - Math.min(sectionWidth, textWidth + 8)) / 2;
        int textRight = textLeft + Math.min(sectionWidth, textWidth + 8);
        graphics.fill(screen.left() + textLeft, screen.top() + firstY - 2, screen.left() + textRight,
                screen.top() + firstY + lines.size() * lineHeight + 1, background);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawCenteredString(screen.font(), lines.get(i), screen.left() + (left + right) / 2,
                    screen.top() + firstY + i * lineHeight, 0xFFFF9B45);
        }
        ScreenRemoteRendering.drawDottedFrame(screen, graphics, left, top, right, bottom, 0xFFFF9B45);
        int iconSize = TerminalScreenLayout.ALERT_ICON_SIZE;
        int iconX = right - iconSize - 1;
        int iconY = top + 1;
        boolean hovered = screen.isPointInside(new TerminalScreenLayout.Point(iconX, iconY), iconSize, mouseX, mouseY);
        screen.hoveredUnavailableIcon |= hovered;
        ResourceLocation icon = hovered ? REPORT_HIGHLIGHTED_TEXTURE : REPORT_TEXTURE;
        graphics.blit(icon, screen.left() + iconX, screen.top() + iconY, iconSize, iconSize,
                0, 0, 20, 20, 20, 20);
    }

    static void drawReplacementNotice(StorageManagerGUIScreen screen, GuiGraphics graphics, TerminalViewPayload.Notice notice,
                                       int left, int top, int right, int bottom, int mouseX, int mouseY) {
        graphics.fill(screen.left() + left + 2, screen.top() + top, screen.left() + right,
                screen.top() + bottom + 1, 0xE01B4D27);
        ScreenRemoteRendering.drawDottedFrame(screen, graphics, left, top, right, bottom, 0xFFB5FFBC);
        Component message = Component.translatable("screen.simplestoragemanager.replacement_notice",
                notice.pos().getX(), notice.pos().getY(), notice.pos().getZ());
        int maxWidth = Math.max(1, right - left - 16);
        List<net.minecraft.util.FormattedCharSequence> lines = screen.font().split(message, maxWidth);
        int lineHeight = 9;
        int firstY = top + Math.max(0, ((bottom - top + 1) - lines.size() * lineHeight) / 2);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawCenteredString(screen.font(), lines.get(i), screen.left() + (left + right) / 2,
                    screen.top() + firstY + i * lineHeight, 0xFFB5FFBC);
        }
        int crossX = right - 9;
        int crossY = top + 2;
        boolean hovered = mouseX >= screen.left() + crossX && mouseX < screen.left() + crossX + 7
                && mouseY >= screen.top() + crossY && mouseY < screen.top() + crossY + 7;
        screen.hoveredNoticeDismiss |= hovered;
        ResourceLocation cross = hovered
                ? CROSS_HIGHLIGHTED_TEXTURE : CROSS_TEXTURE;
        graphics.blit(cross, screen.left() + crossX, screen.top() + crossY, 7, 7,
                0, 0, 14, 14, 14, 14);
    }

    static void renderStaticItems(StorageManagerGUIScreen screen, GuiGraphics graphics) {
        for (int i = 0; i < 4; i++) ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().armorStart + i), screen.variant.armor()[i]);
        ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().offhandIndex), screen.variant.offhand());
        ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().upgradeStart), screen.variant.upgrade3());
        ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().upgradeStart + 1), screen.variant.upgrade2());
        ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().upgradeStart + 2), screen.variant.upgrade1());
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) {
            ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().mainInventoryStart + row * 9 + column),
                    new TerminalScreenLayout.Point(screen.variant.inventoryOrigin().x() + column * 18,
                            screen.variant.inventoryOrigin().y() + row * 18));
        }
        for (int column = 0; column < 9; column++) {
            ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().hotbarStart + column),
                    new TerminalScreenLayout.Point(screen.variant.hotbarOrigin().x() + column * 18, screen.variant.hotbarOrigin().y()));
        }
    }

    static void renderCrafting(StorageManagerGUIScreen screen, GuiGraphics graphics) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().craftingGridStart + row * 3 + column),
                        new TerminalScreenLayout.Point(screen.variant.craftOrigin().x() + column * SLOT_SIZE,
                                screen.variant.craftOrigin().y() + row * SLOT_SIZE));
            }
        }
        ScreenRemoteRendering.renderSlotItem(screen, graphics, screen.menu().slots.get(screen.menu().craftingResultIndex), screen.variant.result());
    }

    static void renderSlotItem(StorageManagerGUIScreen screen, GuiGraphics graphics, Slot slot, TerminalScreenLayout.Point point) {
        ItemStack stack = screen.visualPlayerPreviewItems.getOrDefault(slot.index, slot.getItem());
        if (stack.isEmpty()) return;
        graphics.renderItem(stack, screen.left() + point.x() + 1, screen.top() + point.y() + 1);
        ScreenRemoteRendering.renderItemDecorations(screen, graphics, stack, screen.left() + point.x() + 1, screen.top() + point.y() + 1);
    }

    static void renderItemDecorations(StorageManagerGUIScreen screen, GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (stack.getCount() <= 999) {
            graphics.renderItemDecorations(screen.font(), stack, x, y);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x + 19, y + 9, 0);
        graphics.pose().scale(0.65F, 0.65F, 1.0F);
        graphics.renderItemDecorations(screen.font(), stack, -19, -9);
        graphics.pose().popPose();
    }

    static void drawDottedFrame(StorageManagerGUIScreen screen, GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        for (int x = left; x <= right; x += 4) {
            graphics.fill(screen.left() + x, screen.top() + top, screen.left() + Math.min(x + 2, right + 1), screen.top() + top + 1, color);
            graphics.fill(screen.left() + x, screen.top() + bottom, screen.left() + Math.min(x + 2, right + 1), screen.top() + bottom + 1, color);
        }
        for (int y = top; y <= bottom; y += 4) {
            graphics.fill(screen.left() + left, screen.top() + y, screen.left() + left + 1, screen.top() + Math.min(y + 2, bottom + 1), color);
            graphics.fill(screen.left() + right, screen.top() + y, screen.left() + right + 1, screen.top() + Math.min(y + 2, bottom + 1), color);
        }
    }

    static void renderLabels(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(screen.font(), screen.titleComp(), screen.titleX(), screen.titleY(), 0x404040, false);
        if (screen.view.advanced()) {
            graphics.drawString(screen.font(), Component.literal(ADVANCED_MARK)
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC),
                    screen.titleX() + screen.font().width(screen.titleComp()), screen.titleY(), 0x404040, false);
        }
        if (!screen.view.ownerName().getString().isEmpty()) {
            graphics.pose().pushPose();
            graphics.pose().translate(screen.titleX(), screen.titleY() + screen.font().lineHeight + 3, 0);
            graphics.pose().scale(OWNER_NAME_SCALE, OWNER_NAME_SCALE, 1.0F);
            graphics.drawString(screen.font(), Component.literal(screen.view.ownerName().getString())
                            .withStyle(Style.EMPTY.withBold(true).withItalic(true)),
                    0, 0, 0x404040, false);
            graphics.pose().popPose();
        }
    }

}
