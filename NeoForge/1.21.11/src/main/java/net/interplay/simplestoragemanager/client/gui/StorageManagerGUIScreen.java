package net.interplay.simplestoragemanager.client.gui;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.InputConstants;
import org.joml.Vector2i;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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
public class StorageManagerGUIScreen extends AbstractContainerScreen<StorageManagerGUIMenu>
        implements SimplestoragemanagerModScreens.ScreenAccessor {
    static final Identifier SMALL_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/storage_manager_gui.png");
    static final Identifier BIG_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/storage_manager_gui_big.png");
    static final Identifier SLOT_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/slot.png");
    static final Identifier SCROLLER_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/scroller.png");
    static final Identifier SCROLLER_DISABLED_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/scroller_disabled.png");
    static final Identifier CROSS_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/cross_button.png");
    static final Identifier CROSS_HIGHLIGHTED_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/cross_button_highlighted.png");
    static final Identifier LOCKED_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/locked_button.png");
    static final Identifier LOCKED_HIGHLIGHTED_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/locked_button_highlighted.png");
    static final Identifier UNLOCKED_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/unlocked_button.png");
    static final Identifier UNLOCKED_HIGHLIGHTED_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/unlocked_button_highlighted.png");
    static final Identifier REPORT_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/report_button.png");
    static final Identifier REPORT_HIGHLIGHTED_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/report_button_highlighted.png");
    static final Identifier ORGANIZER_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/organizer.png");
    static final Identifier FILTER_TEXTURE = Identifier.fromNamespaceAndPath(
            "simplestoragemanager", "textures/screens/filter.png");
    static final int SLOT_SIZE = TerminalScreenLayout.SLOT_SIZE;
    static final int SECTION_BUTTON_SIZE = 10;
    static final int SECTION_BUTTON_NONE = 0;
    static final int SECTION_BUTTON_ORGANIZE = 1;
    static final int SECTION_BUTTON_FILTER = 2;
    static final int SECTION_MENU_ORGANIZE_OPTION_COUNT = 4;
    static final int FILTER_MENU_ITEM_COUNT = 2;
    static final int SECTION_MENU_OFFSET_X = 10;
    static final int SECTION_MENU_OFFSET_Y = 10;
    static final String MENU_CHECK_MARK = "\u2714";
    static final int MENU_TITLE_COLOR = 0xFFFFFFFF;
    static final int MENU_OPTION_COLOR = 0xFFfb8f13;
    static final int MENU_OPTION_COLOR_UNSELECTED = 0xFF808080;
    static final String ADVANCED_MARK = " MkII";
    static final float OWNER_NAME_SCALE = 0.5F;
    final Player player;
    TerminalScreenLayout.Variant variant = TerminalScreenLayout.SMALL;
    EditBox searchBar;
    EditBox titleEditBox;
    int titleBoxHeight;
    int editingSection = -1;
    String editingBackupName = "";
    final Map<Integer, TitleScrollAnimation> titleScrollAnimations = new HashMap<>();
    int lastTitleClickSection = -1;
    long lastTitleClickTime;
    double lastTitleClickX;
    double lastTitleClickY;
    TerminalViewPayload view = new TerminalViewPayload(false, 0, 0, List.of(), List.of(), List.of());
    /** Cached layout entries built from the current view; rebuilt only when the view revision changes. */
    List<ClientLayoutEntry> cachedLayoutEntries = null;
    int cachedLayoutRevision = -1;
    /** Incremented whenever the terminal view data used for layout changes. */
    int layoutRevision = 0;
    final Long2ObjectOpenHashMap<ItemStack> remoteItems = new Long2ObjectOpenHashMap<>();
    final Long2IntOpenHashMap remoteSlotLimits = new Long2IntOpenHashMap();
    final Long2ObjectOpenHashMap<UUID> remoteConnectionIds = new Long2ObjectOpenHashMap<>();
    final Long2IntOpenHashMap remoteStorageSlots = new Long2IntOpenHashMap();
    RemoteHit hoveredRemote;
    boolean hoveredUnavailableIcon;
    boolean hoveredNoticeDismiss;
    int hoveredOrganizeSection = -1;
    int hoveredFilterSection = -1;
    boolean sectionMenuOpen;
    int sectionMenuSourceButton = SECTION_BUTTON_NONE;
    int sectionMenuSourceSection = -1;
    /** Selected organize option per section (section index -> option index). */
    final Map<Integer, Integer> sectionSelectedOrganize = new HashMap<>();
    /** Sections currently in filter-edit mode (many may be edited at the same time). */
    final Set<Integer> filterEditSections = new HashSet<>();
    /** Filter entries being edited for each section, transient and client side only. */
    final Map<Integer, List<ItemStack>> filterEditItems = new HashMap<>();
    /** Filter mode being edited for each section (0 = allow, 1 = deny). */
    final Map<Integer, Integer> filterSectionMode = new HashMap<>();
    int sectionMenuX;
    int sectionMenuY;
    final ClientTooltipPositioner sectionMenuPositioner = new ClientTooltipPositioner() {
        @Override
        public org.joml.Vector2ic positionTooltip(int screenWidth, int screenHeight, int mouseX, int mouseY, int tooltipWidth, int tooltipHeight) {
            int x = Math.max(4, Math.min(sectionMenuX, screenWidth - tooltipWidth - 4));
            int y = Math.max(4, Math.min(sectionMenuY, screenHeight - tooltipHeight - 4));
            return new Vector2i(x, y);
        }
    };
    boolean draggingScroller;
    final List<TerminalStorageClickPayload.SlotTarget> remoteDragTargets = new ArrayList<>();
    final Long2ObjectOpenHashMap<ItemStack> remotePreviewItems = new Long2ObjectOpenHashMap<>();
    final Int2ObjectOpenHashMap<ItemStack> playerPreviewItems = new Int2ObjectOpenHashMap<>();
    ItemStack remotePreviewCarried;
    ItemStack remoteDragInitialCarried = ItemStack.EMPTY;
    boolean remoteDragShift;
    int remoteDragMode;
    int itemDragButton = -1;
    boolean itemDragShift;
    boolean itemDragMoved;
    boolean itemDragCreative;
    int itemDragStartSlot = -1;
    final Set<Integer> itemDragSlots = new LinkedHashSet<>();
    long nextOperationSequence;
    long pendingOperationSequence;
    long lastAppliedOperationSequence;
    long nextShiftPreviewRequestId;
    long latestShiftPreviewRequestId;
    long appliedShiftPreviewRequestId;
    boolean shiftDragCommitPending;
    final Int2ObjectOpenHashMap<ItemStack> visualPlayerPreviewItems = new Int2ObjectOpenHashMap<>();
    final Long2ObjectOpenHashMap<ItemStack> visualRemotePreviewItems = new Long2ObjectOpenHashMap<>();
    ItemStack visualRemotePreviewCarried;
    public StorageManagerGUIScreen(StorageManagerGUIMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        player = inventory.player;
        imageWidth = TerminalScreenLayout.SMALL.imageWidth();
        imageHeight = TerminalScreenLayout.SMALL.imageHeight();
    }
    int remoteSlotLimit(long slotKey, ItemStack stack) {
        return remoteSlotLimits.getOrDefault(slotKey, stack.getMaxStackSize());
    }
     void setSectionLabel(int sectionIndex, Component label)  { ScreenViewState.setSectionLabel(this, sectionIndex, label); }

    record SectionButtonHit(int section, int kind) { }
    @Override
    protected void init() {
        int configuredScale = Minecraft.getInstance().options.guiScale().get();
        boolean useBig = TerminalScaleChoice.useBig(configuredScale);
        variant = useBig ? TerminalScreenLayout.BIG : TerminalScreenLayout.SMALL;
        imageWidth = variant.imageWidth();
        imageHeight = variant.imageHeight();
        titleLabelX = variant.mainArea().left();
        super.init();
        searchBar = new EditBox(font, leftPos + variant.searchArea().left(), topPos + variant.searchArea().top(),
                variant.searchArea().width(), variant.searchArea().height(),
                Component.translatable("gui.simplestoragemanager.storage_manager_gui.search_bar"));
        searchBar.setBordered(false);
        searchBar.setTextColor(0xFFFFFFFF);
        searchBar.setTextColorUneditable(0xFFFFFFFF);
        searchBar.setMaxLength(256);
        searchBar.setResponder(ignored -> requestView(0));
        addRenderableWidget(searchBar);
        titleBoxHeight = font.lineHeight + 2;
        titleEditBox = new EditBox(font, 0, 0, TerminalScreenLayout.TITLE_BOX_WIDTH, titleBoxHeight, Component.empty());
        titleEditBox.setBordered(false);
        titleEditBox.setTextColor(0xFFFFFFFF);
        titleEditBox.setTextColorUneditable(0xFFFFFFFF);
        titleEditBox.setMaxLength(256);
        titleEditBox.setResponder(ignored -> { });
        titleEditBox.setVisible(false);
        addRenderableWidget(titleEditBox);
        requestView(0);
    }
    void requestView(int scroll) {
        int clamped = Math.max(0, Math.min(view.maxScroll(), scroll));
        ClientPacketDistributor.sendToServer(new TerminalViewRequestPayload(searchBar == null ? "" : searchBar.getValue(),
                clamped, variant == TerminalScreenLayout.BIG));
    }
    public void applyView(TerminalViewPayload payload)  { ScreenViewState.applyView(this, payload); }

    public void applyConnectionStatus(TerminalConnectionStatusPayload payload)  { ScreenViewState.applyConnectionStatus(this, payload); }

    // Slot tooltips are rendered by this screen because BIG relocates static slots.
    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
    }
    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ScreenRemoteRendering.renderBg(this, graphics, partialTick, mouseX, mouseY);
    }
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        ScreenRemoteRendering.renderLabels(this, graphics, mouseX, mouseY);
    }
    void updateTitleEditBoxRect(int sectionIndex) { ScreenTitleEditing.updateTitleEditBoxRect(this, sectionIndex); }
    void renderSectionMenu(GuiGraphics graphics, int mouseX, int mouseY, int sourceButton) { ScreenSectionMenus.renderSectionMenu(this, graphics, mouseX, mouseY, sourceButton); }
    boolean isFilterEditing(int section) { return ScreenSectionMenus.isFilterEditing(this, section); }
    Slot staticSlotAt(double mouseX, double mouseY) { return ScreenHover.staticSlotAt(this, mouseX, mouseY); }
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        ItemStack carried = menu.getCarried();
        if (visualRemotePreviewCarried != null) menu.setCarried(visualRemotePreviewCarried.copy());
        if (editingSection >= 0 && titleEditBox != null) {
            updateTitleEditBoxRect(editingSection);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (visualRemotePreviewCarried != null) menu.setCarried(carried);
        if (sectionMenuOpen) {
            renderSectionMenu(graphics, mouseX, mouseY, sectionMenuSourceButton);
        }
        ItemStack tooltipStack = menu.terminalStack();
        if (!sectionMenuOpen && isPointInside(variant.cross(), TerminalScreenLayout.BUTTON_SIZE, mouseX, mouseY)) {
            graphics.setComponentTooltipForNextFrame(font,
                    List.of(Component.translatable("gui.simplestoragemanager.storage_manager_gui.clear_crafting")),
                    mouseX, mouseY, tooltipStack);
        } else if (isPointInside(variant.lockButton(), TerminalScreenLayout.LOCK_BUTTON_SIZE, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            String stateKey = view.locked() ? "screen.simplestoragemanager.inventory_lock.disable"
                    : "screen.simplestoragemanager.inventory_lock.enable";
            appendWrappedTooltipLines(lines, font,
                    Component.translatable(stateKey).withStyle(ChatFormatting.WHITE), 180);
            if (minecraft.hasShiftDown()) {
                String descriptionKey = view.locked() ? "screen.simplestoragemanager.inventory_lock.disabled_description"
                        : "screen.simplestoragemanager.inventory_lock.enabled_description";
                appendWrappedTooltipLines(lines, font,
                        Component.translatable(descriptionKey).withStyle(ChatFormatting.GRAY), 180);
            } else {
                appendWrappedTooltipLines(lines, font,
                        Component.translatable("screen.simplestoragemanager.inventory_lock.shift_hint")
                                .withStyle(ChatFormatting.GRAY), 180);
            }
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY, tooltipStack);
        } else if (!sectionMenuOpen && hoveredOrganizeSection >= 0 && view.advanced()
                && !isSearchResultsSection(hoveredOrganizeSection)) {
            graphics.setComponentTooltipForNextFrame(font,
                    List.of(Component.translatable("gui.simplestoragemanager.storage_manager_gui.organize_inventory")),
                    mouseX, mouseY, tooltipStack);
        } else if (!sectionMenuOpen && hoveredFilterSection >= 0 && view.advanced()
                && !isSearchResultsSection(hoveredFilterSection)) {
            if (isFilterEditing(hoveredFilterSection)) {
                graphics.setComponentTooltipForNextFrame(font,
                        List.of(Component.translatable("gui.simplestoragemanager.storage_manager_gui.close_inventory_filter")),
                        mouseX, mouseY, tooltipStack);
            } else {
                graphics.setComponentTooltipForNextFrame(font,
                        List.of(Component.translatable("gui.simplestoragemanager.storage_manager_gui.open_inventory_filter")),
                        mouseX, mouseY, tooltipStack);
            }
        } else if (hoveredNoticeDismiss) {
            graphics.setComponentTooltipForNextFrame(font,
                    List.of(Component.translatable("screen.simplestoragemanager.dismiss_notice")),
                    mouseX, mouseY, tooltipStack);
        } else if (hoveredUnavailableIcon) {
            List<Component> lines = new ArrayList<>();
            appendWrappedTooltipLines(lines, font,
                    Component.translatable("screen.simplestoragemanager.unavailable_tooltip"), 180);
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY, tooltipStack);
        } else if (hoveredRemote != null && !hoveredRemote.stack().isEmpty()) {
            graphics.setTooltipForNextFrame(font, hoveredRemote.stack(), mouseX, mouseY);
        } else {
            Slot hoveredSlot = staticSlotAt(mouseX, mouseY);
            if (hoveredSlot != null && !hoveredSlot.getItem().isEmpty()) {
                graphics.setTooltipForNextFrame(font, hoveredSlot.getItem(), mouseX, mouseY);
            }
        }
    }

    /** Search Results is a virtual section and has no organize/filter buttons or tooltips. */
    private boolean isSearchResultsSection(int index) {
        return index >= 0 && index < view.sections().size() && view.sections().get(index).searchResults();
    }

    private static void appendWrappedTooltipLines(List<Component> out, net.minecraft.client.gui.Font font,
                                                  Component source, int maxWidth) {
        for (net.minecraft.util.FormattedCharSequence line : font.split(source, maxWidth)) {
            StringBuilder text = new StringBuilder();
            line.accept((index, style, codePoint) -> {
                text.appendCodePoint(codePoint);
                return true;
            });
            out.add(Component.literal(text.toString()).withStyle(source.getStyle()));
        }
    }

    public void applyShiftDragPreview(TerminalShiftDragPreviewPayload payload)  { ScreenDragPreview.applyShiftDragPreview(this, payload); }

    @Override
    public void resize(int width, int height) {
        String value = searchBar == null ? "" : searchBar.getValue();
        super.resize(width, height);
        if (editingSection >= 0) ScreenTitleEditing.cancelTitleEdit(this);
        if (searchBar != null) searchBar.setValue(value);
    }
    public void updateMenuState(int elementType, String name, Object state) { }
    boolean isInside(TerminalScreenLayout.Rect rect, double mouseX, double mouseY) {
        return mouseX >= leftPos + rect.left() && mouseX < leftPos + rect.right() + 1
                && mouseY >= topPos + rect.top() && mouseY < topPos + rect.bottom() + 1;
    }
    public Slot getSlotAtRelative(double x, double y)  { return ScreenHover.getSlotAtRelative(this, x, y); }

    public Rect2i getHoveredSlotRect(double mouseX, double mouseY)  { return ScreenHover.getHoveredSlotRect(this, mouseX, mouseY); }

    public ItemStack getHoveredItem(double mouseX, double mouseY) {
        return TerminalHoverHit.hovered(ScreenHover.hoverContext(this), mouseX, mouseY).stack();
    }

    // 1.21.11 replaced the legacy mouse/key methods with input-event records.
    // The interaction logic stays in ScreenInputHandling; `null` means the
    // vanilla container screen should handle the event.
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        Boolean handled = ScreenInputHandling.mouseClicked(this, event);
        return handled != null ? handled : super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        Boolean handled = ScreenInputHandling.mouseDragged(this, event, dragX, dragY);
        return handled != null ? handled : super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        Boolean handled = ScreenInputHandling.mouseReleased(this, event);
        return handled != null ? handled : super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Boolean handled = ScreenInputHandling.mouseScrolled(this, mouseX, mouseY, scrollX, scrollY);
        return handled != null ? handled : super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Boolean handled = ScreenInputHandling.keyPressed(this, event);
        return handled != null ? handled : super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        Boolean handled = ScreenInputHandling.charTyped(this, event);
        return handled != null ? handled : super.charTyped(event);
    }

    boolean pointHit(TerminalScreenLayout.Point point, double x, double y) {
        return x >= point.x() && x < point.x() + 18 && y >= point.y() && y < point.y() + 18;
    }
    boolean isPointInside(TerminalScreenLayout.Point point, int size, double mouseX, double mouseY) {
        return mouseX >= leftPos + point.x() && mouseX < leftPos + point.x() + size
                && mouseY >= topPos + point.y() && mouseY < topPos + point.y() + size;
    }
    long key(int section, int slot) { return ((long) section << 32) | (slot & 0xFFFFFFFFL); }
    int sectionHeight(int slotCount) {
        int rows = Math.max(1, (slotCount + 8) / 9);
        return 12 + rows * SLOT_SIZE + 2 + 4;
    }
    static final class TitleScrollAnimation {
        long startedAtTick = -1L;
    }
    record RemoteHit(int section, int slot, ItemStack stack) { }
    record ClientLayoutEntry(int sectionIndex, TerminalViewPayload.Section section,
                                     TerminalViewPayload.Notice notice) {
        static ClientLayoutEntry section(int index, TerminalViewPayload.Section section) {
            return new ClientLayoutEntry(index, section, null);
        }

        static ClientLayoutEntry notice(TerminalViewPayload.Notice notice) {
            return new ClientLayoutEntry(-1, null, notice);
        }
    }

    // Accessors used by the package-private Screen* helpers.

    final net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu menu() { return menu; }

    final net.minecraft.client.gui.Font font() { return font; }

    final net.minecraft.client.Minecraft mc() { return minecraft; }

    final int left() { return leftPos; }

    final int top() { return topPos; }

    final int titleX() { return titleLabelX; }

    final int titleY() { return titleLabelY; }

    final int imageW() { return imageWidth; }

    final int imageH() { return imageHeight; }

    final net.minecraft.network.chat.Component titleComp() { return title; }

}
