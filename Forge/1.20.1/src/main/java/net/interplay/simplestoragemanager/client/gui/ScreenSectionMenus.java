package net.interplay.simplestoragemanager.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.logic.InventoryFilterLogic;
import net.interplay.simplestoragemanager.network.ModMessages;
import net.interplay.simplestoragemanager.network.TerminalFilterSavePayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;

import java.util.ArrayList;
import java.util.List;

/** Per-section dropdown menus (organize/filter) and the item-filter editor. */
final class ScreenSectionMenus {
    private ScreenSectionMenus() {
    }

    static int[] sectionButtonRects(StorageManagerGUIScreen screen, int top) {
        TerminalScreenLayout.Rect main = screen.variant.mainArea();
        int buttonY = screen.top() + top + 2;
        int organizeButtonRight = screen.left() + main.right() - 2;
        int organizeButtonLeft = organizeButtonRight - StorageManagerGUIScreen.SECTION_BUTTON_SIZE;
        int filterButtonRight = organizeButtonLeft - 2;
        int filterButtonLeft = filterButtonRight - StorageManagerGUIScreen.SECTION_BUTTON_SIZE;
        return new int[]{filterButtonLeft, filterButtonRight, organizeButtonLeft, organizeButtonRight, buttonY};
    }

    static StorageManagerGUIScreen.SectionButtonHit sectionButtonHit(StorageManagerGUIScreen screen,
                                                                     double mouseX, double mouseY) {
        TerminalScreenLayout.Rect area = screen.variant.contentArea();
        if (!screen.isInside(area, mouseX, mouseY)) return null;
        if (!screen.view.advanced()) return null;
        int cursor = area.top() + 2 - screen.view.scrollOffset();
        for (StorageManagerGUIScreen.ClientLayoutEntry entry : ScreenHover.layoutEntries(screen)) {
            if (entry.notice() != null) {
                cursor += screen.sectionHeight(entry.notice().slotCount());
                continue;
            }
            TerminalViewPayload.Section section = entry.section();
            int rows = Math.max(1, (section.slotCount() + 8) / 9);
            int top = cursor;
            int slotY = top + 12;
            int bottom = slotY + rows * StorageManagerGUIScreen.SLOT_SIZE + 2;
            // Os botões só existem quando o inventário está disponível e não é a seção
            // sintética "Search Results" (que reúne vários inventários).
            if (section.connectionStatus() == ConnectionStatus.AVAILABLE && !section.searchResults()) {
                int[] rects = sectionButtonRects(screen, top);
                int filterButtonLeft = rects[0], filterButtonRight = rects[1];
                int organizeButtonLeft = rects[2], organizeButtonRight = rects[3], buttonY = rects[4];

                boolean organizeHovered = mouseX >= organizeButtonLeft && mouseX < organizeButtonRight
                        && mouseY >= buttonY && mouseY < buttonY + StorageManagerGUIScreen.SECTION_BUTTON_SIZE;
                boolean filterHovered = mouseX >= filterButtonLeft && mouseX < filterButtonRight
                        && mouseY >= buttonY && mouseY < buttonY + StorageManagerGUIScreen.SECTION_BUTTON_SIZE;

                if (organizeHovered) return new StorageManagerGUIScreen.SectionButtonHit(
                        entry.sectionIndex(), StorageManagerGUIScreen.SECTION_BUTTON_ORGANIZE);
                if (filterHovered) return new StorageManagerGUIScreen.SectionButtonHit(
                        entry.sectionIndex(), StorageManagerGUIScreen.SECTION_BUTTON_FILTER);
            }
            cursor = bottom + 4;
        }
        return null;
    }

    static void handleSectionButtonClick(StorageManagerGUIScreen screen, int button) {
        if (button != 0) return;
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        // No additional functionality - just play the click sound
    }

    static void openSectionMenu(StorageManagerGUIScreen screen, int sourceButton, int sourceSection,
                                double mouseX, double mouseY) {
        screen.sectionMenuOpen = true;
        screen.sectionMenuSourceButton = sourceButton;
        screen.sectionMenuSourceSection = sourceSection;
        screen.sectionMenuX = (int) Math.round(mouseX) + StorageManagerGUIScreen.SECTION_MENU_OFFSET_X;
        screen.sectionMenuY = (int) Math.round(mouseY) + StorageManagerGUIScreen.SECTION_MENU_OFFSET_Y;
    }

    static void closeSectionMenu(StorageManagerGUIScreen screen) {
        screen.sectionMenuOpen = false;
    }

    static void toggleFilterEditMode(StorageManagerGUIScreen screen, int section) {
        if (section < 0 || section >= screen.view.sections().size()) return;
        if (screen.view.sections().get(section).connectionStatus() != ConnectionStatus.AVAILABLE) return;
        if (screen.filterEditSections.contains(section)) {
            saveFilter(screen, section);
        } else {
            startFilterEdit(screen, section);
        }
    }

    static void startFilterEdit(StorageManagerGUIScreen screen, int section) {
        TerminalViewPayload.Section sectionView = screen.view.sections().get(section);
        screen.filterEditSections.add(section);
        List<ItemStack> working = new ArrayList<>(sectionView.filterItems().size());
        for (ItemStack stack : sectionView.filterItems()) working.add(stack.copy());
        screen.filterEditItems.put(section, working);
        screen.filterSectionMode.putIfAbsent(section, sectionView.filterAllow() ? 0 : 1);
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    static void saveFilter(StorageManagerGUIScreen screen, int section) {
        TerminalViewPayload.Section sectionView = screen.view.sections().get(section);
        List<ItemStack> saved = sectionView.filterItems();
        List<ItemStack> current = screen.filterEditItems.getOrDefault(section, List.of());
        int savedMode = sectionView.filterAllow() ? 0 : 1;
        int currentMode = screen.filterSectionMode.getOrDefault(section, savedMode);
        // Sem alterações nos itens nem na opção do dropdown: apenas desativa, nada a salvar.
        if (filterListsEqual(current, saved) && currentMode == savedMode) {
            screen.filterEditSections.remove(section);
            screen.filterEditItems.remove(section);
            screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return;
        }
        ModMessages.sendToServer(new TerminalFilterSavePayload(section, currentMode,
                current.stream().map(ItemStack::copy).filter(stack -> !stack.isEmpty()).toList()));
        screen.filterEditSections.remove(section);
        screen.filterEditItems.remove(section);
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    static boolean filterListsEqual(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            ItemStack left = a.get(i);
            ItemStack right = b.get(i);
            if (left.isEmpty() && right.isEmpty()) continue;
            if (left.isEmpty() || right.isEmpty()) return false;
            if (left.getCount() != right.getCount()) return false;
            if (!InventoryFilterLogic.matchesFilterItem(left, right)) return false;
        }
        return true;
    }

    static void handleFilterSlotClick(StorageManagerGUIScreen screen, int section, int slot, int button) {
        if (button != 0 && button != 1) return;
        if (!screen.filterEditSections.contains(section)) return;
        ItemStack carried = screen.menu().getCarried();
        List<ItemStack> items = new ArrayList<>(screen.filterEditItems.getOrDefault(section, List.of()));
        while (items.size() <= slot) items.add(ItemStack.EMPTY);
        boolean slotHas = !items.get(slot).isEmpty();
        if (carried.isEmpty()) {
            if (slotHas) items.set(slot, ItemStack.EMPTY);
        } else {
            // Cria uma cópia de uma unidade sem consumir o cursor nem tocar no inventário físico.
            items.set(slot, InventoryFilterLogic.filterCopy(carried));
        }
        screen.filterEditItems.put(section, items);
    }

    static void clearFilterSlot(StorageManagerGUIScreen screen, int section, int slot) {
        if (!screen.filterEditSections.contains(section)) return;
        List<ItemStack> items = screen.filterEditItems.get(section);
        if (items == null) return;
        while (items.size() <= slot) items.add(ItemStack.EMPTY);
        items.set(slot, ItemStack.EMPTY);
        screen.filterEditItems.put(section, items);
    }

    static boolean isFilterEditing(StorageManagerGUIScreen screen, int section) {
        return screen.filterEditSections.contains(section);
    }

    static ItemStack filterSlotStack(StorageManagerGUIScreen screen, int section, int slot) {
        List<ItemStack> items = screen.filterEditItems.get(section);
        if (items == null || slot < 0 || slot >= items.size()) return ItemStack.EMPTY;
        return items.get(slot);
    }

    static void selectSectionMenuOption(StorageManagerGUIScreen screen, int sourceButton, int option) {
        if (sourceButton == StorageManagerGUIScreen.SECTION_BUTTON_ORGANIZE) {
            screen.sectionSelectedOrganize.put(screen.sectionMenuSourceSection, option);
        } else if (screen.sectionMenuSourceSection >= 0) {
            screen.filterSectionMode.put(screen.sectionMenuSourceSection, option);
        }
        screen.sectionMenuOpen = false;
        screen.mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    static int sectionMenuSelectedOrganizeFor(StorageManagerGUIScreen screen, int section) {
        Integer selected = screen.sectionSelectedOrganize.get(section);
        return selected == null ? 0 : selected;
    }

    static int sectionMenuSelectedFor(StorageManagerGUIScreen screen, int sourceButton) {
        if (sourceButton == StorageManagerGUIScreen.SECTION_BUTTON_ORGANIZE) {
            // Primeira opção é o padrão quando nada foi selecionado ainda.
            return sectionMenuSelectedOrganizeFor(screen, screen.sectionMenuSourceSection);
        }
        int section = screen.sectionMenuSourceSection;
        if (section >= 0 && section < screen.view.sections().size()) {
            Integer edited = screen.filterSectionMode.get(section);
            if (edited != null) return edited;
            return screen.view.sections().get(section).filterAllow() ? 0 : 1;
        }
        return 0;
    }

    static int sectionMenuLineCount(int sourceButton) {
        if (sourceButton == StorageManagerGUIScreen.SECTION_BUTTON_ORGANIZE) {
            // A primeira linha é o título ("Organizar por:"), não selecionável; as demais são as opções.
            return StorageManagerGUIScreen.SECTION_MENU_ORGANIZE_OPTION_COUNT + 1;
        }
        // A primeira linha é o título ("Tipo de Filtro:"), não selecionável; as demais são as opções.
        return StorageManagerGUIScreen.FILTER_MENU_ITEM_COUNT + 1;
    }

    static boolean sectionMenuLineSelectable(int sourceButton, int line) {
        // A primeira linha (título) de qualquer menu não é selecionável; as demais são opções.
        return line > 0;
    }

    static MutableComponent sectionMenuLine(StorageManagerGUIScreen screen, int sourceButton, int line) {
        if (sourceButton == StorageManagerGUIScreen.SECTION_BUTTON_ORGANIZE && line == 0) {
            return Component.translatable("gui.simplestoragemanager.storage_manager_gui.organize_by")
                    .withStyle(Style.EMPTY.withColor(StorageManagerGUIScreen.MENU_TITLE_COLOR));
        }
        if (sourceButton == StorageManagerGUIScreen.SECTION_BUTTON_FILTER && line == 0) {
            return Component.translatable("gui.simplestoragemanager.storage_manager_gui.filter_type")
                    .withStyle(Style.EMPTY.withColor(StorageManagerGUIScreen.MENU_TITLE_COLOR));
        }
        int option = line - 1;
        MutableComponent text = Component.translatable(sectionMenuTranslationKey(sourceButton, option));
        int spaceWidth = screen.font().width(" ");
        int checkmarkWidth = screen.font().width(Component.literal(StorageManagerGUIScreen.MENU_CHECK_MARK));
        int reservedWidth = checkmarkWidth + spaceWidth;
        int selected = sectionMenuSelectedFor(screen, sourceButton);
        boolean isSelected = option == selected;
        // Checkmark em negrito apenas na opção selecionada.
        String prefix = isSelected
                ? StorageManagerGUIScreen.MENU_CHECK_MARK + " "
                : " ".repeat(Math.max(1, (int) Math.ceil((double) reservedWidth / spaceWidth)));
        MutableComponent prefixComponent = Component.literal(prefix);
        if (isSelected) {
            prefixComponent = prefixComponent.withStyle(Style.EMPTY.withBold(true));
        }
        MutableComponent lineComponent = prefixComponent.append(text);
        int color = isSelected ? StorageManagerGUIScreen.MENU_OPTION_COLOR
                : StorageManagerGUIScreen.MENU_OPTION_COLOR_UNSELECTED;
        return lineComponent.withStyle(Style.EMPTY.withColor(color));
    }

    static String sectionMenuTranslationKey(int sourceButton, int option) {
        if (sourceButton == StorageManagerGUIScreen.SECTION_BUTTON_ORGANIZE) {
            return switch (option) {
                case 0 -> "gui.simplestoragemanager.storage_manager_gui.organize_by_name";
                case 1 -> "gui.simplestoragemanager.storage_manager_gui.organize_by_quantity";
                case 2 -> "gui.simplestoragemanager.storage_manager_gui.organize_by_item_type";
                case 3 -> "gui.simplestoragemanager.storage_manager_gui.organize_by_mod";
                default -> "";
            };
        }
        return switch (option) {
            case 0 -> "gui.simplestoragemanager.storage_manager_gui.filter_allow";
            case 1 -> "gui.simplestoragemanager.storage_manager_gui.filter_deny";
            default -> "";
        };
    }

    static int sectionMenuOptionAt(StorageManagerGUIScreen screen, double mouseX, double mouseY, int sourceButton) {
        List<MutableComponent> lines = new ArrayList<>();
        int widest = 0;
        for (int line = 0; line < sectionMenuLineCount(sourceButton); line++) {
            if (!sectionMenuLineSelectable(sourceButton, line)) continue;
            MutableComponent menuLine = sectionMenuLine(screen, sourceButton, line);
            lines.add(menuLine);
            widest = Math.max(widest, screen.font().width(menuLine));
        }
        int menuWidth = Math.max(1, widest + 4);
        int lineHeight = screen.font().lineHeight;
        for (int line = 0; line < sectionMenuLineCount(sourceButton); line++) {
            if (!sectionMenuLineSelectable(sourceButton, line)) continue;
            MutableComponent menuLine = sectionMenuLine(screen, sourceButton, line);
            List<net.minecraft.util.FormattedCharSequence> split = screen.font().split(menuLine, menuWidth);
            if (!split.isEmpty()) {
                int left = screen.sectionMenuX;
                int top = screen.sectionMenuY + line * lineHeight;
                int right = left + screen.font().width(split.get(0));
                int bottom = top + lineHeight;
                // O último pixel vertical de cada linha ainda pertence a essa linha.
                if (mouseX >= left && mouseX < right && mouseY >= top && mouseY <= bottom) {
                    return line - 1;
                }
            }
        }
        return -1;
    }

    static void renderSectionMenu(StorageManagerGUIScreen screen, GuiGraphics graphics,
                                  int mouseX, int mouseY, int sourceButton) {
        List<MutableComponent> lines = new ArrayList<>();
        int widest = 0;
        for (int line = 0; line < sectionMenuLineCount(sourceButton); line++) {
            MutableComponent menuLine = sectionMenuLine(screen, sourceButton, line);
            lines.add(menuLine);
            widest = Math.max(widest, screen.font().width(menuLine));
        }
        List<net.minecraft.util.FormattedCharSequence> rendered = new ArrayList<>();
        int menuWidth = Math.max(1, widest + 4);
        for (MutableComponent line : lines) {
            rendered.addAll(screen.font().split(line, menuWidth));
        }
        graphics.renderTooltip(screen.font(), rendered, screen.sectionMenuPositioner, mouseX, mouseY);
    }

    static boolean handleSectionMenuClick(StorageManagerGUIScreen screen, double mouseX, double mouseY,
                                          int button, int sourceButton) {
        int option = sectionMenuOptionAt(screen, mouseX, mouseY, sourceButton);
        if (option >= 0 && (button == 0 || button == 1)) {
            selectSectionMenuOption(screen, sourceButton, option);
            return true;
        }
        closeSectionMenu(screen);
        return true;
    }
}
