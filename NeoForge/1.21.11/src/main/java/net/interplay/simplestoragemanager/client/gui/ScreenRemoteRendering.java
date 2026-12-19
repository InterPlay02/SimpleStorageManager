package net.interplay.simplestoragemanager.client.gui;
import net.minecraft.client.renderer.RenderPipelines;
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
final class ScreenRemoteRendering {
    private ScreenRemoteRendering() { }

    static void renderBg(StorageManagerGUIScreen screen, GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        TerminalScreenLayout.Variant variant = screen.variant;
        int leftPos = screen.left();
        int topPos = screen.top();
        int imageWidth = screen.imageW();
        int imageHeight = screen.imageH();
        graphics.blit(RenderPipelines.GUI_TEXTURED, variant == TerminalScreenLayout.BIG ? BIG_TEXTURE : SMALL_TEXTURE,
                leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);

        renderPlayer(screen, graphics, mouseX, mouseY);
        TerminalScreenLayout.Rect area = variant.contentArea();
        int clipLeft = leftPos + area.left();
        int clipTop = topPos + area.top();
        int clipRight = leftPos + area.right() + 1;
        int clipBottom = topPos + area.bottom() + 1;
        graphics.enableScissor(clipLeft, clipTop, clipRight, clipBottom);
        drawRemoteSections(screen, graphics, mouseX, mouseY);
        graphics.disableScissor();

        boolean enabled = screen.view.maxScroll() > 0 && !screen.view.sections().isEmpty();
        Identifier scroller = enabled ? SCROLLER_TEXTURE : SCROLLER_DISABLED_TEXTURE;
        int travel = variant.scrollTrack().height() - 15;
        int scrollerY = variant.scrollTrack().top();
        if (enabled && screen.view.maxScroll() > 0) {
            scrollerY += (int) ((double) screen.view.scrollOffset() / screen.view.maxScroll() * travel);
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, scroller, leftPos + variant.scrollTrack().left(), topPos + scrollerY,
                0, 0, 12, 15, 12, 15);
        renderStaticItems(screen, graphics);
        renderCrafting(screen, graphics);
        Identifier cross = screen.isPointInside(variant.cross(), TerminalScreenLayout.BUTTON_SIZE, mouseX, mouseY)
                ? CROSS_HIGHLIGHTED_TEXTURE : CROSS_TEXTURE;
        graphics.blit(RenderPipelines.GUI_TEXTURED, cross, leftPos + variant.cross().x(), topPos + variant.cross().y(),
                0, 0, TerminalScreenLayout.BUTTON_SIZE, TerminalScreenLayout.BUTTON_SIZE,
                TerminalScreenLayout.BUTTON_SIZE, TerminalScreenLayout.BUTTON_SIZE);
        boolean lockHovered = screen.isPointInside(variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE,
                mouseX, mouseY);
        Identifier lockTexture = screen.view.locked()
                ? (lockHovered ? LOCKED_HIGHLIGHTED_TEXTURE : LOCKED_TEXTURE)
                : (lockHovered ? UNLOCKED_HIGHLIGHTED_TEXTURE : UNLOCKED_TEXTURE);
        graphics.blit(RenderPipelines.GUI_TEXTURED, lockTexture, leftPos + variant.lockButton().x(), topPos + variant.lockButton().y(),
                0, 0, TerminalScreenLayout.LOCK_BUTTON_SIZE, TerminalScreenLayout.LOCK_BUTTON_SIZE,
                20, 20, 20, 20);
    }

    static void renderPlayer(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        final Player player = screen.player;
        TerminalScreenLayout.Variant variant = screen.variant;
        int leftPos = screen.left();
        int topPos = screen.top();
InventoryScreen.renderEntityInInventoryFollowsMouse(graphics,
                leftPos + variant.playerPortrait().left(), topPos + variant.playerPortrait().top(),
                leftPos + variant.playerPortrait().right(), topPos + variant.playerPortrait().bottom(),
                30, 0.0625F, mouseX, mouseY, player);
    }

    static void drawRemoteSections(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        int editingSection = screen.editingSection;
        int hoveredFilterSection = screen.hoveredFilterSection;
        boolean hoveredNoticeDismiss = screen.hoveredNoticeDismiss;
        int hoveredOrganizeSection = screen.hoveredOrganizeSection;
        RemoteHit hoveredRemote = screen.hoveredRemote;
        boolean hoveredUnavailableIcon = screen.hoveredUnavailableIcon;
        final Long2ObjectOpenHashMap<ItemStack> remoteItems = screen.remoteItems;
        TerminalScreenLayout.Variant variant = screen.variant;
        final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems = screen.visualRemotePreviewItems;
        net.minecraft.client.gui.Font font = screen.font();
        net.minecraft.client.Minecraft minecraft = screen.mc();
        int leftPos = screen.left();
        int topPos = screen.top();
TerminalScreenLayout.Rect area = variant.contentArea();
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
                    drawReplacementNotice(screen, graphics, entry.notice(), area.left(), cursor, area.right(), bottom,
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
            drawDottedFrame(screen, graphics, area.left(), top, area.right(), bottom,
                    unavailable ? 0xFFFF9B45 : 0xFFD0D0D0);
            boolean filterEditing = ScreenSectionMenus.isFilterEditing(screen, index);
            if (filterEditing) {
                // O título fica travado como "Editor de Filtro de Itens" enquanto edita o filtro.
                ScreenTitleEditing.drawClippedTitle(screen, graphics,
                        Component.translatable("gui.simplestoragemanager.storage_manager_gui.filter_editor_title"),
                        leftPos + area.left() + 4, topPos + top + 2, 0.0);
            } else if (editingSection == index) {
                ScreenTitleEditing.updateTitleEditBoxRect(screen, index);
            } else {
                String titleText = section.label().getString();
                int textWidth = ScreenTitleEditing.measureTitleWidth(screen, titleText);
                int maxScroll = TerminalTitleLogic.scrollRange(textWidth, TerminalScreenLayout.TITLE_BOX_WIDTH);
                double offset = ScreenTitleEditing.animatedTitleOffset(screen, index, maxScroll);
                int titleX = leftPos + area.left() + 4;
                int titleY = topPos + top + 2;
                ScreenTitleEditing.drawClippedTitle(screen, graphics, section.label(), titleX, titleY, offset);
            }

            for (int slot = 0; slot < section.slotCount(); slot++) {
                int x = area.left() + (slot % 9) * SLOT_SIZE;
                int y = slotY + (slot / 9) * SLOT_SIZE;
                if (y + SLOT_SIZE > viewportTop && y < viewportBottom) {
                    graphics.blit(RenderPipelines.GUI_TEXTURED, SLOT_TEXTURE, leftPos + x, topPos + y, 0, 0, 18, 18, 18, 18);
                    ItemStack stack;
                    if (filterEditing) {
                        stack = ScreenSectionMenus.filterSlotStack(screen, index, slot);
                    } else {
                        stack = visualRemotePreviewItems.getOrDefault(screen.key(index, slot),
                                remoteItems.getOrDefault(screen.key(index, slot), ItemStack.EMPTY));
                    }
                    if (!stack.isEmpty()) {
                        int itemX = leftPos + x + TerminalScreenLayout.ITEM_OFFSET;
                        int itemY = topPos + y + TerminalScreenLayout.ITEM_OFFSET;
                        graphics.renderItem(stack, itemX, itemY);
                        renderItemDecorations(screen, graphics, stack, itemX, itemY);
                    }
                    if (screen.isInside(area, mouseX, mouseY)
                            && mouseX >= leftPos + x && mouseX < leftPos + x + 18
                            && mouseY >= topPos + y && mouseY < topPos + y + 18) {
                        screen.hoveredRemote = new RemoteHit(index, slot, stack);
                    }
                }
            }
            if (unavailable) {
                drawUnavailable(screen, graphics, section, area.left(), top, area.right(), bottom, mouseX, mouseY);
            }

            // Search Results has no filter/organize configuration: never draw (or hover) its buttons.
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
                graphics.blit(RenderPipelines.GUI_TEXTURED, ORGANIZER_TEXTURE, organizeButtonLeft, buttonY,
                        0, 0, SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE, 18, 18, 18, 18);
                graphics.blit(RenderPipelines.GUI_TEXTURED, FILTER_TEXTURE, filterButtonLeft, buttonY,
                        0, 0, SECTION_BUTTON_SIZE, SECTION_BUTTON_SIZE, 18, 18, 18, 18);
            }
            cursor = bottom + 4;
        }
        if (screen.view.sections().isEmpty() && screen.view.notices().isEmpty()) {
            Component message = Component.translatable("screen.simplestoragemanager.no_inventories");
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(message, Math.max(1, area.width() - 12));
            int lineHeight = font.lineHeight;
            int firstY = area.top() + Math.max(0, (area.height() - lines.size() * lineHeight) / 2);
            int centerX = leftPos + (area.left() + area.right()) / 2;
            for (int i = 0; i < lines.size(); i++) {
                graphics.drawCenteredString(font, lines.get(i), centerX, topPos + firstY + i * lineHeight, 0xFFD0D0D0);
            }
        }
    }

    static void renderStaticItems(StorageManagerGUIScreen screen, GuiGraphics graphics) {
        TerminalScreenLayout.Variant variant = screen.variant;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
for (int i = 0; i < 4; i++) renderSlotItem(screen, graphics, menu.slots.get(menu.armorStart + i), variant.armor()[i]);
        renderSlotItem(screen, graphics, menu.slots.get(menu.offhandIndex), variant.offhand());
        renderSlotItem(screen, graphics, menu.slots.get(menu.upgradeStart), variant.upgrade3());
        renderSlotItem(screen, graphics, menu.slots.get(menu.upgradeStart + 1), variant.upgrade2());
        renderSlotItem(screen, graphics, menu.slots.get(menu.upgradeStart + 2), variant.upgrade1());
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) {
            renderSlotItem(screen, graphics, menu.slots.get(menu.mainInventoryStart + row * 9 + column),
                    new TerminalScreenLayout.Point(variant.inventoryOrigin().x() + column * 18,
                            variant.inventoryOrigin().y() + row * 18));
        }
        for (int column = 0; column < 9; column++) {
            renderSlotItem(screen, graphics, menu.slots.get(menu.hotbarStart + column),
                    new TerminalScreenLayout.Point(variant.hotbarOrigin().x() + column * 18, variant.hotbarOrigin().y()));
        }
    }

    static void renderCrafting(StorageManagerGUIScreen screen, GuiGraphics graphics) {
        TerminalScreenLayout.Variant variant = screen.variant;
        net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu = screen.menu();
for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                renderSlotItem(screen, graphics, menu.slots.get(menu.craftingGridStart + row * 3 + column),
                        new TerminalScreenLayout.Point(variant.craftOrigin().x() + column * SLOT_SIZE,
                                variant.craftOrigin().y() + row * SLOT_SIZE));
            }
        }
        renderSlotItem(screen, graphics, menu.slots.get(menu.craftingResultIndex), variant.result());
    }

    static void renderSlotItem(StorageManagerGUIScreen screen, GuiGraphics graphics, Slot slot, TerminalScreenLayout.Point point) {
        final Int2ObjectOpenHashMap<ItemStack> visualPlayerPreviewItems = screen.visualPlayerPreviewItems;
        int leftPos = screen.left();
        int topPos = screen.top();
ItemStack stack = visualPlayerPreviewItems.getOrDefault(slot.index, slot.getItem());
        if (stack.isEmpty()) return;
        graphics.renderItem(stack, leftPos + point.x() + 1, topPos + point.y() + 1);
        renderItemDecorations(screen, graphics, stack, leftPos + point.x() + 1, topPos + point.y() + 1);
    }

    static void renderItemDecorations(StorageManagerGUIScreen screen, GuiGraphics graphics, ItemStack stack, int x, int y) {
        net.minecraft.client.gui.Font font = screen.font();
        if (stack.getCount() <= 999) {
            graphics.renderItemDecorations(font, stack, x, y);
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 19, y + 9);
        graphics.pose().scale(0.65F, 0.65F);
        graphics.renderItemDecorations(font, stack, -19, -9);
        graphics.pose().popMatrix();
    }

    static void drawDottedFrame(StorageManagerGUIScreen screen, GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        int leftPos = screen.left();
        int topPos = screen.top();
for (int x = left; x <= right; x += 4) {
            graphics.fill(leftPos + x, topPos + top, leftPos + Math.min(x + 2, right + 1), topPos + top + 1, color);
            graphics.fill(leftPos + x, topPos + bottom, leftPos + Math.min(x + 2, right + 1), topPos + bottom + 1, color);
        }
        for (int y = top; y <= bottom; y += 4) {
            graphics.fill(leftPos + left, topPos + y, leftPos + left + 1, topPos + Math.min(y + 2, bottom + 1), color);
            graphics.fill(leftPos + right, topPos + y, leftPos + right + 1, topPos + Math.min(y + 2, bottom + 1), color);
        }
    }

    static void renderLabels(StorageManagerGUIScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        net.minecraft.client.gui.Font font = screen.font();
        int titleLabelX = screen.titleX();
        int titleLabelY = screen.titleY();
        net.minecraft.network.chat.Component title = screen.titleComp();
graphics.drawString(font, title, titleLabelX, titleLabelY, 0xFF404040, false);
        if (screen.view.advanced()) {
            graphics.drawString(font, Component.literal(ADVANCED_MARK)
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC),
                    titleLabelX + font.width(title), titleLabelY, 0xFF404040, false);
        }
        if (!screen.view.ownerName().getString().isEmpty()) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(titleLabelX, titleLabelY + font.lineHeight + 3);
            graphics.pose().scale(OWNER_NAME_SCALE, OWNER_NAME_SCALE);
            graphics.drawString(font, Component.literal(screen.view.ownerName().getString())
                            .withStyle(Style.EMPTY.withBold(true).withItalic(true)),
                    0, 0, 0xFF404040, false);
            graphics.pose().popMatrix();
        }
    }

    static void drawUnavailable(StorageManagerGUIScreen screen, GuiGraphics graphics,
                                TerminalViewPayload.Section section, int left, int top,
                                int right, int bottom, int mouseX, int mouseY) {
        int leftPos = screen.left();
        int topPos = screen.top();
        net.minecraft.client.gui.Font font = screen.font();
        int sectionWidth = right - left + 1;
        int sectionHeight = bottom - top + 1;
        int background = 0xE015120F;
        graphics.fill(leftPos + left, topPos + top, leftPos + right + 1,
                topPos + bottom + 1, background);
        graphics.enableScissor(leftPos + left, topPos + top, leftPos + right + 1,
                topPos + bottom + 1);
        for (int stripe = -sectionHeight / 3; stripe < sectionWidth; stripe += 10) {
            for (int y = top; y <= bottom; y += 3) {
                int x = left + stripe + (y - top) / 3;
                graphics.fill(leftPos + x, topPos + y, leftPos + x + 3,
                        topPos + Math.min(y + 3, bottom + 1), 0xFFFF9B45);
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
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(message, maxWidth);
        int lineHeight = 9;
        int firstY = top + Math.max(0, ((bottom - top + 1) - lines.size() * lineHeight) / 2);
        int textWidth = 0;
        for (net.minecraft.util.FormattedCharSequence line : lines) {
            textWidth = Math.max(textWidth, font.width(line));
        }
        int textLeft = left + (sectionWidth - Math.min(sectionWidth, textWidth + 8)) / 2;
        int textRight = textLeft + Math.min(sectionWidth, textWidth + 8);
        graphics.fill(leftPos + textLeft, topPos + firstY - 2, leftPos + textRight,
                topPos + firstY + lines.size() * lineHeight + 1, background);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawCenteredString(font, lines.get(i), leftPos + (left + right) / 2,
                    topPos + firstY + i * lineHeight, 0xFFFF9B45);
        }
        drawDottedFrame(screen, graphics, left, top, right, bottom, 0xFFFF9B45);
        int iconSize = TerminalScreenLayout.ALERT_ICON_SIZE;
        int iconX = right - iconSize - 1;
        int iconY = top + 1;
        boolean hovered = screen.isPointInside(new TerminalScreenLayout.Point(iconX, iconY), iconSize,
                mouseX, mouseY);
        screen.hoveredUnavailableIcon |= hovered;
        Identifier icon = hovered ? REPORT_HIGHLIGHTED_TEXTURE : REPORT_TEXTURE;
        graphics.blit(RenderPipelines.GUI_TEXTURED, icon, leftPos + iconX, topPos + iconY,
                0, 0, iconSize, iconSize, 20, 20, 20, 20);
    }

    static void drawReplacementNotice(StorageManagerGUIScreen screen, GuiGraphics graphics,
                                      TerminalViewPayload.Notice notice, int left, int top,
                                      int right, int bottom, int mouseX, int mouseY) {
        int leftPos = screen.left();
        int topPos = screen.top();
        net.minecraft.client.gui.Font font = screen.font();
        graphics.fill(leftPos + left + 2, topPos + top, leftPos + right,
                topPos + bottom + 1, 0xE01B4D27);
        drawDottedFrame(screen, graphics, left, top, right, bottom, 0xFFB5FFBC);
        Component message = Component.translatable("screen.simplestoragemanager.replacement_notice",
                notice.pos().getX(), notice.pos().getY(), notice.pos().getZ());
        int maxWidth = Math.max(1, right - left - 16);
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(message, maxWidth);
        int lineHeight = 9;
        int firstY = top + Math.max(0, ((bottom - top + 1) - lines.size() * lineHeight) / 2);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawCenteredString(font, lines.get(i), leftPos + (left + right) / 2,
                    topPos + firstY + i * lineHeight, 0xFFB5FFBC);
        }
        int crossX = right - 9;
        int crossY = top + 2;
        boolean hovered = mouseX >= leftPos + crossX && mouseX < leftPos + crossX + 7
                && mouseY >= topPos + crossY && mouseY < topPos + crossY + 7;
        screen.hoveredNoticeDismiss |= hovered;
        Identifier cross = hovered ? CROSS_HIGHLIGHTED_TEXTURE : CROSS_TEXTURE;
        graphics.blit(RenderPipelines.GUI_TEXTURED, cross, leftPos + crossX, topPos + crossY,
                0, 0, 7, 7, 14, 14, 14, 14);
    }

}
