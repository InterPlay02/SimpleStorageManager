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
import net.interplay.simplestoragemanager.integration.LegendaryTooltipsCompat;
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
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.Rect2i;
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
import org.joml.Matrix3x2fStack;
import org.joml.Vector2i;

public class StorageManagerGUIScreen extends AbstractContainerScreen<StorageManagerGUIMenu> implements SimplestoragemanagerModScreens.ScreenAccessor {
   static final Identifier SMALL_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/storage_manager_gui.png");
   static final Identifier BIG_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/storage_manager_gui_big.png");
   static final Identifier SLOT_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/slot.png");
   static final Identifier SCROLLER_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/scroller.png");
   static final Identifier SCROLLER_DISABLED_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/scroller_disabled.png");
   static final Identifier CROSS_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/cross_button.png");
   static final Identifier CROSS_HIGHLIGHTED_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/cross_button_highlighted.png");
   static final Identifier LOCKED_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/locked_button.png");
   static final Identifier LOCKED_HIGHLIGHTED_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/locked_button_highlighted.png");
   static final Identifier UNLOCKED_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/unlocked_button.png");
   static final Identifier UNLOCKED_HIGHLIGHTED_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/unlocked_button_highlighted.png");
   static final Identifier REPORT_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/report_button.png");
   static final Identifier REPORT_HIGHLIGHTED_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/report_button_highlighted.png");
   static final Identifier ORGANIZER_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/organizer.png");
   static final Identifier FILTER_TEXTURE = Identifier.fromNamespaceAndPath("simplestoragemanager", "textures/screens/filter.png");
   static final int SECTION_BUTTON_SIZE = 10;
   static final int SECTION_BUTTON_ORGANIZE = 1;
   static final int SECTION_BUTTON_FILTER = 2;
   static final int SECTION_MENU_ORGANIZE_OPTION_COUNT = 4;
   static final int FILTER_MENU_ITEM_COUNT = 2;
   static final int SECTION_MENU_OFFSET_X = 10;
   static final int SECTION_MENU_OFFSET_Y = 10;
   static final String MENU_CHECK_MARK = "✔";
   static final int MENU_TITLE_COLOR = -1;
   // 0xFF444444: cor padrão usada por AbstractContainerScreen.renderLabels() na vanilla.
   static final int VANILLA_TITLE_COLOR = -12566464;
   static final int MENU_OPTION_COLOR = -291053;
   static final int MENU_OPTION_COLOR_UNSELECTED = -8355712;
   static final String ADVANCED_MARK = " MkII";
   static final float OWNER_NAME_SCALE = 0.5F;
   // Title coordinates are relative to the GUI texture: renderLabels() is called after
   // GuiGraphics is translated by (leftPos, topPos), so leftPos/topPos must NOT be added here.
   static final int MAIN_TITLE_LABEL_Y = 7;
   final Player player;
   TerminalScreenLayout.Variant variant;
   EditBox searchBar;
   EditBox titleEditBox;
   int titleBoxHeight;
   int editingSection;
   String editingBackupName;
   final Map<Integer, TitleScrollAnimation> titleScrollAnimations;
   int lastTitleClickSection;
   long lastTitleClickTime;
   double lastTitleClickX;
   double lastTitleClickY;
   TerminalViewPayload view;
   List<ClientLayoutEntry> cachedLayoutEntries;
   int cachedLayoutRevision;
   int layoutRevision;
   final Long2ObjectOpenHashMap<ItemStack> remoteItems;
   final Long2IntOpenHashMap remoteSlotLimits;
   final Long2ObjectOpenHashMap<UUID> remoteConnectionIds;
   final Long2IntOpenHashMap remoteStorageSlots;
   RemoteHit hoveredRemote;
   boolean hoveredUnavailableIcon;
   boolean hoveredNoticeDismiss;
   int hoveredOrganizeSection;
   int hoveredFilterSection;
   boolean sectionMenuOpen;
   int sectionMenuSourceButton;
   int sectionMenuSourceSection;
   final Map<Integer, Integer> sectionSelectedOrganize;
   final Set<Integer> filterEditSections;
   final Map<Integer, List<ItemStack>> filterEditItems;
   final Map<Integer, Integer> filterSectionMode;
   int sectionMenuX;
   int sectionMenuY;
   final ClientTooltipPositioner sectionMenuPositioner;
   boolean draggingScroller;
   final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets;
   final Long2ObjectOpenHashMap<ItemStack> remotePreviewItems;
   final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems;
   ItemStack remotePreviewCarried;
   ItemStack remoteDragInitialCarried;
   boolean remoteDragShift;
   int remoteDragMode;
   int itemDragButton;
   boolean itemDragShift;
   boolean itemDragMoved;
   boolean itemDragCreative;
   int itemDragStartSlot;
   final Set<Integer> itemDragSlots;
   long nextOperationSequence;
   long pendingOperationSequence;
   long lastAppliedOperationSequence;
   long nextShiftPreviewRequestId;
   long latestShiftPreviewRequestId;
   long appliedShiftPreviewRequestId;
   boolean shiftDragCommitPending;
   final Int2ObjectOpenHashMap<ItemStack> visualPlayerPreviewItems;
   final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems;
   ItemStack visualRemotePreviewCarried;

   public StorageManagerGUIScreen(StorageManagerGUIMenu menu, Inventory inventory, Component title) {
      super(menu, inventory, title);
      this.variant = TerminalScreenLayout.SMALL;
      this.editingSection = -1;
      this.editingBackupName = "";
      this.titleScrollAnimations = new HashMap<>();
      this.lastTitleClickSection = -1;
      this.view = new TerminalViewPayload(false, 0, 0, List.of(), List.of(), List.of());
      this.cachedLayoutEntries = null;
      this.cachedLayoutRevision = -1;
      this.layoutRevision = 0;
      this.remoteItems = new Long2ObjectOpenHashMap<>();
      this.remoteSlotLimits = new Long2IntOpenHashMap();
      this.remoteConnectionIds = new Long2ObjectOpenHashMap<>();
      this.remoteStorageSlots = new Long2IntOpenHashMap();
      this.hoveredOrganizeSection = -1;
      this.hoveredFilterSection = -1;
      this.sectionMenuSourceButton = 0;
      this.sectionMenuSourceSection = -1;
      this.sectionSelectedOrganize = new HashMap<>();
      this.filterEditSections = new HashSet<>();
      this.filterEditItems = new HashMap<>();
      this.filterSectionMode = new HashMap<>();
      this.sectionMenuPositioner = new ClientTooltipPositioner() {
         public Vector2i positionTooltip(int guiLeft, int guiTop, int mouseX, int mouseY, int width, int height) {
            int x = Math.max(4, Math.min(StorageManagerGUIScreen.this.sectionMenuX, guiLeft - width - 4));
            int y = Math.max(4, Math.min(StorageManagerGUIScreen.this.sectionMenuY, guiTop - height - 4));
            return new Vector2i(x, y);
         }
      };
      this.remoteDragTargets = new ArrayList<>();
      this.remotePreviewItems = new Long2ObjectOpenHashMap<>();
      this.playerPreviewItems = new Int2ObjectOpenHashMap<>();
      this.remoteDragInitialCarried = ItemStack.EMPTY;
      this.itemDragButton = -1;
      this.itemDragStartSlot = -1;
      this.itemDragSlots = new LinkedHashSet<>();
      this.visualPlayerPreviewItems = new Int2ObjectOpenHashMap<>();
      this.visualRemotePreviewItems = new Long2ObjectOpenHashMap<>();
      this.player = inventory.player;
      this.imageWidth = TerminalScreenLayout.SMALL.imageWidth();
      this.imageHeight = TerminalScreenLayout.SMALL.imageHeight();
   }

   int remoteSlotLimit(long slotKey, ItemStack stack) {
      return this.remoteSlotLimits.getOrDefault(slotKey, stack.getMaxStackSize());
   }

   int measureTitleWidth(String text)  {
        return ScreenTitleEditing.measureTitleWidth(this, text);
    }

   double animatedTitleOffset(int sectionIndex, int maxScroll)  {
        return ScreenTitleEditing.animatedTitleOffset(this, sectionIndex, maxScroll);
    }

   void drawClippedTitle(GuiGraphics graphics, Component label, int titleX, int titleY, double offset)  {
        ScreenTitleEditing.drawClippedTitle(this, graphics, label, titleX, titleY, offset);
    }

   void updateTitleEditBoxRect(int sectionIndex)  {
        ScreenTitleEditing.updateTitleEditBoxRect(this, sectionIndex);
    }

   void startTitleEdit(int sectionIndex)  {
        ScreenTitleEditing.startTitleEdit(this, sectionIndex);
    }

   void confirmTitleEdit()  {
        ScreenTitleEditing.confirmTitleEdit(this);
    }

   void cancelTitleEdit()  {
        ScreenTitleEditing.cancelTitleEdit(this);
    }

   void setSectionLabel(int sectionIndex, Component label)  {
        ScreenViewState.setSectionLabel(this, sectionIndex, label);
    }

   int titleSectionAt(double mouseX, double mouseY)  {
        return ScreenTitleEditing.titleSectionAt(this, mouseX, mouseY);
    }

   void handleTitleClick(int sectionIndex, double mouseX, double mouseY, int button)  {
        ScreenTitleEditing.handleTitleClick(this, sectionIndex, mouseX, mouseY, button);
    }

   int[] sectionButtonRects(int top)  {
        return ScreenSectionMenus.sectionButtonRects(this, top);
    }

   SectionButtonHit sectionButtonHit(double mouseX, double mouseY)  {
        return ScreenSectionMenus.sectionButtonHit(this, mouseX, mouseY);
    }

   /** True for the synthetic Search Results section, which never offers filter/sort buttons. */
   boolean sectionIsSearchResults(int index)  {
        return index >= 0 && index < this.view.sections().size()
                && this.view.sections().get(index).searchResults();
    }

   void handleSectionButtonClick(int button)  {
        ScreenSectionMenus.handleSectionButtonClick(this, button);
    }

   void openSectionMenu(int sourceButton, int sourceSection, double mouseX, double mouseY)  {
        ScreenSectionMenus.openSectionMenu(this, sourceButton, sourceSection, mouseX, mouseY);
    }

   void closeSectionMenu()  {
        ScreenSectionMenus.closeSectionMenu(this);
    }

   void toggleFilterEditMode(int section)  {
        ScreenSectionMenus.toggleFilterEditMode(this, section);
    }

   void startFilterEdit(int section)  {
        ScreenSectionMenus.startFilterEdit(this, section);
    }

   void saveFilter(int section)  {
        ScreenSectionMenus.saveFilter(this, section);
    }


   void handleFilterSlotClick(int section, int slot, int button)  {
        ScreenSectionMenus.handleFilterSlotClick(this, section, slot, button);
    }

   void clearFilterSlot(int section, int slot)  {
        ScreenSectionMenus.clearFilterSlot(this, section, slot);
    }

   boolean isFilterEditing(int section)  {
        return ScreenSectionMenus.isFilterEditing(this, section);
    }

   ItemStack filterSlotStack(int section, int slot)  {
        return ScreenSectionMenus.filterSlotStack(this, section, slot);
    }

   void selectSectionMenuOption(int sourceButton, int option)  {
        ScreenSectionMenus.selectSectionMenuOption(this, sourceButton, option);
    }

   int sectionMenuSelectedOrganizeFor(int section)  {
        return ScreenSectionMenus.sectionMenuSelectedOrganizeFor(this, section);
    }

   int sectionMenuSelectedFor(int sourceButton)  {
        return ScreenSectionMenus.sectionMenuSelectedFor(this, sourceButton);
    }

   int sectionMenuLineCount(int sourceButton)  {
        return ScreenSectionMenus.sectionMenuLineCount(this, sourceButton);
    }

   boolean sectionMenuLineSelectable(int sourceButton, int line)  {
        return ScreenSectionMenus.sectionMenuLineSelectable(this, sourceButton, line);
    }

   MutableComponent sectionMenuLine(int sourceButton, int line)  {
        return ScreenSectionMenus.sectionMenuLine(this, sourceButton, line);
    }

   String sectionMenuTranslationKey(int sourceButton, int option)  {
        return ScreenSectionMenus.sectionMenuTranslationKey(this, sourceButton, option);
    }

   int sectionMenuOptionAt(double mouseX, double mouseY, int sourceButton)  {
        return ScreenSectionMenus.sectionMenuOptionAt(this, mouseX, mouseY, sourceButton);
    }

   void renderSectionMenu(GuiGraphics graphics, int mouseX, int mouseY, int sourceButton)  {
        ScreenSectionMenus.renderSectionMenu(this, graphics, mouseX, mouseY, sourceButton);
    }

   boolean handleSectionMenuClick(double mouseX, double mouseY, int button, int sourceButton)  {
        return ScreenSectionMenus.handleSectionMenuClick(this, mouseX, mouseY, button, sourceButton);
    }

   protected void init() {
      int configuredScale = Minecraft.getInstance().options.guiScale().get();
      boolean useBig = TerminalScaleChoice.useBig(configuredScale);
      this.variant = useBig ? TerminalScreenLayout.BIG : TerminalScreenLayout.SMALL;
      this.imageWidth = this.variant.imageWidth();
      this.imageHeight = this.variant.imageHeight();
      super.init();
      this.titleLabelX = this.variant.mainArea().left();
      this.titleLabelY = MAIN_TITLE_LABEL_Y;
      this.searchBar = new EditBox(this.font, this.leftPos + this.variant.searchArea().left(), this.topPos + this.variant.searchArea().top(), this.variant.searchArea().width(), this.variant.searchArea().height(), Component.translatable("gui.simplestoragemanager.storage_manager_gui.search_bar"));
      this.searchBar.setBordered(false);
      this.searchBar.setTextColor(0xFFFFFFFF);
      this.searchBar.setTextColorUneditable(0xFFFFFFFF);
      this.searchBar.setMaxLength(256);
      this.searchBar.setResponder((ignored) -> this.requestView(0));
      this.addRenderableWidget(this.searchBar);
      Objects.requireNonNull(this.font);
      this.titleBoxHeight = 9 + 2;
      this.titleEditBox = new EditBox(this.font, 0, 0, TerminalScreenLayout.TITLE_BOX_WIDTH, this.titleBoxHeight, Component.empty());
      this.titleEditBox.setBordered(false);
      this.titleEditBox.setTextColor(0xFFFFFFFF);
      this.titleEditBox.setTextColorUneditable(0xFFFFFFFF);
      this.titleEditBox.setMaxLength(256);
      this.titleEditBox.setResponder((ignored) -> {
      });
      this.titleEditBox.setVisible(false);
      this.addRenderableWidget(this.titleEditBox);
      this.requestView(0);
   }

   void requestView(int scroll) {
      int clamped = Math.max(0, Math.min(this.view.maxScroll(), scroll));
      ClientPlayNetworking.send(new TerminalViewRequestPayload(this.searchBar == null ? "" : this.searchBar.getValue(), clamped, this.variant == TerminalScreenLayout.BIG));
   }

   public void applyView(TerminalViewPayload payload)  {
        ScreenViewState.applyView(this, payload);
    }

   void applyOriginSlotLimits(TerminalViewPayload payload)  {
        ScreenViewState.applyOriginSlotLimits(this, payload);
    }

   public void applyConnectionStatus(TerminalConnectionStatusPayload payload)  {
        ScreenViewState.applyConnectionStatus(this, payload);
    }

   protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY)  {
        ScreenRemoteRendering.renderBg(this, graphics, partialTick, mouseX, mouseY);
    }

   void renderPlayer(GuiGraphics graphics, int mouseX, int mouseY)  {
        ScreenRemoteRendering.renderPlayer(this, graphics, mouseX, mouseY);
    }

   void drawRemoteSections(GuiGraphics graphics, int mouseX, int mouseY)  {
        ScreenRemoteRendering.drawRemoteSections(this, graphics, mouseX, mouseY);
    }

   void drawUnavailable(GuiGraphics graphics, TerminalViewPayload.Section section, int left, int top, int right, int bottom, int mouseX, int mouseY)  {
        ScreenRemoteRendering.drawUnavailable(this, graphics, section, left, top, right, bottom, mouseX, mouseY);
    }

   void drawReplacementNotice(GuiGraphics graphics, TerminalViewPayload.Notice notice, int left, int top, int right, int bottom, int mouseX, int mouseY)  {
        ScreenRemoteRendering.drawReplacementNotice(this, graphics, notice, left, top, right, bottom, mouseX, mouseY);
    }

   void renderStaticItems(GuiGraphics graphics)  {
        ScreenRemoteRendering.renderStaticItems(this, graphics);
    }

   void renderCrafting(GuiGraphics graphics)  {
        ScreenRemoteRendering.renderCrafting(this, graphics);
    }

   void renderSlotItem(GuiGraphics graphics, Slot slot, TerminalScreenLayout.Point point)  {
        ScreenRemoteRendering.renderSlotItem(this, graphics, slot, point);
    }

   void renderItemDecorations(GuiGraphics graphics, ItemStack stack, int x, int y)  {
        ScreenRemoteRendering.renderItemDecorations(this, graphics, stack, x, y);
    }

   void drawDottedFrame(GuiGraphics graphics, int left, int top, int right, int bottom, int color)  {
        ScreenRemoteRendering.drawDottedFrame(this, graphics, left, top, right, bottom, color);
    }

   protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)  {
        ScreenRemoteRendering.renderLabels(this, graphics, mouseX, mouseY);
    }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      ItemStack carried = this.menu.getCarried();
      if (this.visualRemotePreviewCarried != null) {
         this.menu.setCarried(this.visualRemotePreviewCarried.copy());
      }

      if (this.editingSection >= 0 && this.titleEditBox != null) {
         this.updateTitleEditBoxRect(this.editingSection);
      }

      super.render(graphics, mouseX, mouseY, partialTick);
      if (this.visualRemotePreviewCarried != null) {
         this.menu.setCarried(carried);
      }

      if (this.sectionMenuOpen) {
         this.renderSectionMenu(graphics, mouseX, mouseY, this.sectionMenuSourceButton);
      }

      // Tooltips que não são de item vão pelo caminho padrão de componentes do Minecraft
      // com o ItemStack do terminal associado (ver LegendaryTooltipsCompat), como na
      // versão NeoForge 1.21.11, para o Legendary Tooltips desenhar a borda sem trocar
      // o texto de cada botão pelas linhas do item.
      if (!this.sectionMenuOpen && this.isPointInside(this.variant.cross(), TerminalScreenLayout.BUTTON_SIZE, (double)mouseX, (double)mouseY)) {
         LegendaryTooltipsCompat.setCustomTooltip(graphics, this.font,
                 List.of(Component.translatable("gui.simplestoragemanager.storage_manager_gui.clear_crafting")),
                 mouseX, mouseY, this.menu.terminalStack());
      } else if (this.isPointInside(this.variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE, (double)mouseX, (double)mouseY)) {
         List<Component> lines = new ArrayList<>();
         String stateKey = this.view.locked() ? "screen.simplestoragemanager.inventory_lock.disable" : "screen.simplestoragemanager.inventory_lock.enable";
         appendWrappedTooltipLines(lines, this.font,
                 Component.translatable(stateKey).withStyle(ChatFormatting.WHITE), 180);
         if (ScreenInputHandling.hasShiftDown()) {
            String descriptionKey = this.view.locked() ? "screen.simplestoragemanager.inventory_lock.disabled_description" : "screen.simplestoragemanager.inventory_lock.enabled_description";
            appendWrappedTooltipLines(lines, this.font,
                    Component.translatable(descriptionKey).withStyle(ChatFormatting.GRAY), 180);
         } else {
            appendWrappedTooltipLines(lines, this.font,
                    Component.translatable("screen.simplestoragemanager.inventory_lock.shift_hint")
                            .withStyle(ChatFormatting.GRAY), 180);
         }

         LegendaryTooltipsCompat.setCustomTooltip(graphics, this.font, lines, mouseX, mouseY, this.menu.terminalStack());
      } else if (!this.sectionMenuOpen && this.hoveredOrganizeSection >= 0 && this.view.advanced()
              && !this.sectionIsSearchResults(this.hoveredOrganizeSection)) {
         LegendaryTooltipsCompat.setCustomTooltip(graphics, this.font,
                 List.of(Component.translatable("gui.simplestoragemanager.storage_manager_gui.organize_inventory")),
                 mouseX, mouseY, this.menu.terminalStack());
      } else if (!this.sectionMenuOpen && this.hoveredFilterSection >= 0 && this.view.advanced()
              && !this.sectionIsSearchResults(this.hoveredFilterSection)) {
         if (this.isFilterEditing(this.hoveredFilterSection)) {
            LegendaryTooltipsCompat.setCustomTooltip(graphics, this.font,
                    List.of(Component.translatable("gui.simplestoragemanager.storage_manager_gui.close_inventory_filter")),
                    mouseX, mouseY, this.menu.terminalStack());
         } else {
            LegendaryTooltipsCompat.setCustomTooltip(graphics, this.font,
                    List.of(Component.translatable("gui.simplestoragemanager.storage_manager_gui.open_inventory_filter")),
                    mouseX, mouseY, this.menu.terminalStack());
         }
      } else if (this.hoveredNoticeDismiss) {
         LegendaryTooltipsCompat.setCustomTooltip(graphics, this.font,
                 List.of(Component.translatable("screen.simplestoragemanager.dismiss_notice")),
                 mouseX, mouseY, this.menu.terminalStack());
      } else if (this.hoveredUnavailableIcon) {
         List<Component> lines = new ArrayList<>();
         appendWrappedTooltipLines(lines, this.font,
                 Component.translatable("screen.simplestoragemanager.unavailable_tooltip"), 180);
         LegendaryTooltipsCompat.setCustomTooltip(graphics, this.font, lines, mouseX, mouseY, this.menu.terminalStack());
      } else if (this.hoveredRemote != null && !this.hoveredRemote.stack().isEmpty()) {
         graphics.setTooltipForNextFrame(this.font, this.hoveredRemote.stack(), mouseX, mouseY);
      } else {
         Slot hoveredSlot = this.staticSlotAt((double)mouseX, (double)mouseY);
         if (hoveredSlot != null && !hoveredSlot.getItem().isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, hoveredSlot.getItem(), mouseX, mouseY);
         }
      }


   }

   // As tooltips dos slots são renderizadas por esta tela (o BIG reloca os slots estáticos);
   // o caminho padrão do AbstractContainerScreen fica vazio, como no NeoForge 1.21.11.
   @Override
   protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
   }

   private static void appendWrappedTooltipLines(List<Component> out, Font font,
                                                 Component source, int maxWidth) {
      for (FormattedCharSequence line : font.split(source, maxWidth)) {
         StringBuilder text = new StringBuilder();
         line.accept((index, style, codePoint) -> {
            text.appendCodePoint(codePoint);
            return true;
         });
         out.add(Component.literal(text.toString()).withStyle(source.getStyle()));
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)  {
        Boolean handled = ScreenInputHandling.mouseClicked(this, event, doubleClick);
        return handled != null ? handled : super.mouseClicked(event, doubleClick);
    }

   boolean isCreativePickButton(MouseButtonEvent event)  {
        return ScreenInputHandling.isCreativePickButton(this, event);
    }

   boolean isManualDragStartAllowed(ItemStack carried, boolean startInOriginInventory, boolean startInPlayerInventory)  {
        return ScreenDragPreview.isManualDragStartAllowed(this, carried, startInOriginInventory, startInPlayerInventory);
    }

   boolean isPlayerInventoryDragStartSlot(int slotIndex)  {
        return ScreenDragPreview.isPlayerInventoryDragStartSlot(this, slotIndex);
    }

   boolean isCraftingDragStartSlot(int slotIndex)  {
        return ScreenDragPreview.isCraftingDragStartSlot(this, slotIndex);
    }

   boolean isRemoteDragStartInOrigin(RemoteHit hit)  {
        return ScreenDragPreview.isRemoteDragStartInOrigin(this, hit);
    }

   void clearItemDragState()  {
        ScreenDragPreview.clearItemDragState(this);
    }

   void beginRemoteDrag(RemoteHit hit, int button, boolean shift, boolean creative)  {
        ScreenDragPreview.beginRemoteDrag(this, hit, button, shift, creative);
    }

   void beginStaticDrag(Slot slot, int button, boolean shift, boolean creative)  {
        ScreenDragPreview.beginStaticDrag(this, slot, button, shift, creative);
    }

   void addStaticDragTarget(Slot slot)  {
        ScreenDragPreview.addStaticDragTarget(this, slot);
    }

   void updateCombinedPreview()  {
        ScreenDragPreview.updateCombinedPreview(this);
    }

   void updateStaticPreview()  {
        ScreenDragPreview.updateStaticPreview(this);
    }

   void updateShiftPreview()  {
        ScreenDragPreview.updateShiftPreview(this);
    }

   boolean isUpgradeExtractionShiftDrag()  {
        return ScreenDragPreview.isUpgradeExtractionShiftDrag(this);
    }

   void updateUpgradeExtractionPreview()  {
        ScreenDragPreview.updateUpgradeExtractionPreview(this);
    }

   public void applyShiftDragPreview(TerminalShiftDragPreviewPayload payload)  {
        ScreenDragPreview.applyShiftDragPreview(this, payload);
    }

   void finishItemDrag()  {
        ScreenDragPreview.finishItemDrag(this);
    }

   void sendShiftDragCommit()  {
        ScreenDragPreview.sendShiftDragCommit(this);
    }

   void cancelPendingShiftDrag()  {
        ScreenDragPreview.cancelPendingShiftDrag(this);
    }

   void addRemoteDragTarget(RemoteHit hit)  {
        ScreenDragPreview.addRemoteDragTarget(this, hit);
    }

   void finishDragWhenCarriedIsEmpty()  {
        ScreenDragPreview.finishDragWhenCarriedIsEmpty(this);
    }

   int eligibleDragSlotCount()  {
        return ScreenDragPreview.eligibleDragSlotCount(this);
    }

   void updateRemotePreview()  {
        ScreenDragPreview.updateRemotePreview(this);
    }

   void insertPreviewIntoPlayerInventory(ItemStack moving)  {
        ScreenDragPreview.insertPreviewIntoPlayerInventory(this, moving);
    }

   void clearRemotePreview()  {
        ScreenDragPreview.clearRemotePreview(this);
    }

   void publishVisualPreview()  {
        ScreenDragPreview.publishVisualPreview(this);
    }

   void clearVisualPreview()  {
        ScreenDragPreview.clearVisualPreview(this);
    }

   RemoteHit remoteHitAt(double mouseX, double mouseY)  {
        return ScreenHover.remoteHitAt(this, mouseX, mouseY);
    }

   boolean clickNotice(double mouseX, double mouseY)  {
        return ScreenHover.clickNotice(this, mouseX, mouseY);
    }

   Slot staticSlotAt(double mouseX, double mouseY)  {
        return ScreenHover.staticSlotAt(this, mouseX, mouseY);
    }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY)  {
        Boolean handled = ScreenInputHandling.mouseDragged(this, event, dragX, dragY);
        return handled != null ? handled : super.mouseDragged(event, dragX, dragY);
    }

   public boolean mouseReleased(MouseButtonEvent event)  {
        Boolean handled = ScreenInputHandling.mouseReleased(this, event);
        return handled != null ? handled : super.mouseReleased(event);
    }

   void updateScroll(double mouseY)  {
        ScreenInputHandling.updateScroll(this, mouseY);
    }

   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)  {
        Boolean handled = ScreenInputHandling.mouseScrolled(this, mouseX, mouseY, scrollX, scrollY);
        return handled != null ? handled : super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

   public boolean keyPressed(KeyEvent event)  {
        Boolean handled = ScreenInputHandling.keyPressed(this, event);
        return handled != null ? handled : super.keyPressed(event);
    }

   public boolean charTyped(CharacterEvent event)  {
        Boolean handled = ScreenInputHandling.charTyped(this, event);
        return handled != null ? handled : super.charTyped(event);
    }

   public void resize(int width, int height) {
      String value = this.searchBar == null ? "" : this.searchBar.getValue();
      super.resize(width, height);
      if (this.editingSection >= 0) {
         this.cancelTitleEdit();
      }

      if (this.searchBar != null) {
         this.searchBar.setValue(value);
      }

   }

   public void updateMenuState(int elementType, String name, Object state) {
   }

   boolean isInside(TerminalScreenLayout.Rect rect, double mouseX, double mouseY) {
      return mouseX >= (double)(this.leftPos + rect.left()) && mouseX < (double)(this.leftPos + rect.right() + 1) && mouseY >= (double)(this.topPos + rect.top()) && mouseY < (double)(this.topPos + rect.bottom() + 1);
   }

   public int getGuiLeft() {
      return this.leftPos;
   }

   public int getGuiTop() {
      return this.topPos;
   }

   public Slot getSlotAtRelative(double x, double y)  {
        return ScreenHover.getSlotAtRelative(this, x, y);
    }

   /** Item sob o mouse em coordenadas absolutas da tela, incluindo os baús remotos. */
   public ItemStack getHoveredItem(double mouseX, double mouseY) {
      RemoteHit remote = this.remoteHitAt(mouseX, mouseY);
      if (remote != null && !remote.stack().isEmpty()) {
         return remote.stack();
      }

      Slot slot = this.getSlotAtRelative(mouseX - (double)this.leftPos, mouseY - (double)this.topPos);
      if (slot != null && !slot.getItem().isEmpty()) {
         return slot.getItem();
      }

      if (this.pointHit(this.variant.result(), mouseX - (double)this.leftPos, mouseY - (double)this.topPos)) {
         ItemStack result = this.menu.slots.get(this.menu.craftingResultIndex).getItem();
         if (!result.isEmpty()) {
            return result;
         }
      }

      return ItemStack.EMPTY;
   }

   /** Retângulo absoluto do slot sob o mouse (integração com o JEI); {@code null} sem item. */
   public Rect2i getHoveredSlotRect(double mouseX, double mouseY) {
      return ScreenHover.getHoveredSlotRect(this, mouseX, mouseY);
   }

   boolean pointHit(TerminalScreenLayout.Point point, double x, double y) {
      return x >= (double)point.x() && x < (double)(point.x() + TerminalScreenLayout.SLOT_SIZE) && y >= (double)point.y() && y < (double)(point.y() + TerminalScreenLayout.SLOT_SIZE);
   }

   boolean isPointInside(TerminalScreenLayout.Point point, int size, double mouseX, double mouseY) {
      return mouseX >= (double)(this.leftPos + point.x()) && mouseX < (double)(this.leftPos + point.x() + size) && mouseY >= (double)(this.topPos + point.y()) && mouseY < (double)(this.topPos + point.y() + size);
   }

   long key(int section, int slot) {
      return (long)section << 32 | (long)slot & 4294967295L;
   }

   List<ClientLayoutEntry> layoutEntries()  {
        return ScreenHover.layoutEntries(this);
    }

   int sectionHeight(int slotCount) {
      int rows = Math.max(1, (slotCount + 8) / 9);
      return 12 + rows * TerminalScreenLayout.SLOT_SIZE + 2 + 4;
   }

   static record SectionButtonHit(int section, int kind) {
   }

   static final class TitleScrollAnimation {
      long startedAtTick = -1L;
   }

   static record RemoteHit(int section, int slot, ItemStack stack) {
   }

   static record ClientLayoutEntry(int sectionIndex, TerminalViewPayload.Section section, TerminalViewPayload.Notice notice) {
      static ClientLayoutEntry section(int index, TerminalViewPayload.Section section) {
         return new ClientLayoutEntry(index, section, null);
      }

      static ClientLayoutEntry notice(TerminalViewPayload.Notice notice) {
         return new ClientLayoutEntry(-1, null, notice);
      }
   }

    StorageManagerGUIMenu menu() { return menu; }
    Minecraft mc() { return minecraft; }
    Font font() { return font; }
    int left() { return leftPos; }
    int top() { return topPos; }
    int imageW() { return imageWidth; }
    int imageH() { return imageHeight; }
    Component titleComp() { return title; }
    int titleX() { return titleLabelX; }
    int titleY() { return titleLabelY; }
}
