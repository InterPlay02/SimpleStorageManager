package net.interplay.simplestoragemanager.client.gui;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModScreens;
import net.interplay.simplestoragemanager.logic.TerminalScaleChoice;
import net.interplay.simplestoragemanager.network.ModMessages;
import net.interplay.simplestoragemanager.network.TerminalConnectionStatusPayload;
import net.interplay.simplestoragemanager.network.TerminalShiftDragPreviewPayload;
import net.interplay.simplestoragemanager.network.TerminalStorageClickPayload;
import net.interplay.simplestoragemanager.network.TerminalViewPayload;
import net.interplay.simplestoragemanager.network.TerminalViewRequestPayload;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Terminal GUI. The original monolithic screen was split into package-private helper classes
 * ({@code Screen*}) that operate on this instance; this class keeps the original public API.
 */
public class StorageManagerGUIScreen extends AbstractContainerScreen<StorageManagerGUIMenu>
        implements SimplestoragemanagerModScreens.ScreenAccessor {
    static final ResourceLocation SMALL_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/storage_manager_gui.png");
    static final ResourceLocation BIG_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/storage_manager_gui_big.png");
    static final ResourceLocation SLOT_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/slot.png");
    static final ResourceLocation SCROLLER_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/scroller.png");
    static final ResourceLocation SCROLLER_DISABLED_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/scroller_disabled.png");
    static final ResourceLocation CROSS_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/cross_button.png");
    static final ResourceLocation CROSS_HIGHLIGHTED_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/cross_button_highlighted.png");
    static final ResourceLocation LOCKED_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/locked_button.png");
    static final ResourceLocation LOCKED_HIGHLIGHTED_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/locked_button_highlighted.png");
    static final ResourceLocation UNLOCKED_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/unlocked_button.png");
    static final ResourceLocation UNLOCKED_HIGHLIGHTED_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/unlocked_button_highlighted.png");
    static final ResourceLocation REPORT_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/report_button.png");
    static final ResourceLocation REPORT_HIGHLIGHTED_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/report_button_highlighted.png");
    static final ResourceLocation ORGANIZER_TEXTURE = new ResourceLocation(
            "simplestoragemanager", "textures/screens/organizer.png");
    static final ResourceLocation FILTER_TEXTURE = new ResourceLocation(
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
    TerminalViewPayload view = new TerminalViewPayload(false, 0, 0, List.of(), List.of(), List.of(),
            false, List.of(), 0, List.of(), true, false, Component.empty());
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
        public Vector2i positionTooltip(int guiLeft, int guiTop, int mouseX, int mouseY, int width, int height) {
            int x = Math.max(4, Math.min(sectionMenuX, guiLeft - width - 4));
            int y = Math.max(4, Math.min(sectionMenuY, guiTop - height - 4));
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
        searchBar.setTextColor(0xFFFFFF);
        searchBar.setTextColorUneditable(0xFFFFFF);
        searchBar.setMaxLength(256);
        searchBar.setResponder(ignored -> requestView(0));
        addRenderableWidget(searchBar);
        titleBoxHeight = font.lineHeight + 2;
        titleEditBox = new EditBox(font, 0, 0, TerminalScreenLayout.TITLE_BOX_WIDTH, titleBoxHeight, Component.empty());
        titleEditBox.setBordered(false);
        titleEditBox.setTextColor(0xFFFFFF);
        titleEditBox.setTextColorUneditable(0xFFFFFF);
        titleEditBox.setMaxLength(256);
        titleEditBox.setResponder(ignored -> { });
        titleEditBox.setVisible(false);
        addRenderableWidget(titleEditBox);
        requestView(0);
    }

    void requestView(int scroll) {
        int clamped = Math.max(0, Math.min(view.maxScroll(), scroll));
        ModMessages.sendToServer(new TerminalViewRequestPayload(searchBar == null ? "" : searchBar.getValue(),
                clamped, variant == TerminalScreenLayout.BIG));
    }

    // --- Public API kept identical to the original screen ---

    public void applyView(TerminalViewPayload payload) {
        ScreenViewState.applyView(this, payload);
    }

    public void applyConnectionStatus(TerminalConnectionStatusPayload payload) {
        ScreenViewState.applyConnectionStatus(this, payload);
    }

    public void applyShiftDragPreview(TerminalShiftDragPreviewPayload payload) {
        ScreenDragPreview.applyShiftDragPreview(this, payload);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Boolean handled = ScreenInputHandling.mouseClicked(this, mouseX, mouseY, button);
        return handled != null ? handled : super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        Boolean handled = ScreenInputHandling.mouseDragged(this, mouseX, mouseY, button, dragX, dragY);
        return handled != null ? handled : super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        Boolean handled = ScreenInputHandling.mouseReleased(this, mouseX, mouseY, button);
        return handled != null ? handled : super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        Boolean handled = ScreenInputHandling.mouseScrolled(this, mouseX, mouseY, scrollY);
        return handled != null ? handled : super.mouseScrolled(mouseX, mouseY, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Boolean handled = ScreenInputHandling.keyPressed(this, keyCode, scanCode, modifiers);
        return handled != null ? handled : super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        Boolean handled = ScreenInputHandling.charTyped(this, codePoint, modifiers);
        return handled != null ? handled : super.charTyped(codePoint, modifiers);
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        String value = searchBar == null ? "" : searchBar.getValue();
        super.resize(minecraft, width, height);
        if (editingSection >= 0) ScreenTitleEditing.cancelTitleEdit(this);
        if (searchBar != null) searchBar.setValue(value);
    }

    @Override
    public void updateMenuState(int elementType, String name, Object state) {
    }

    public Slot getSlotAtRelative(double x, double y) {
        return ScreenHover.getSlotAtRelative(this, x, y);
    }

    public ItemStack getHoveredItem(double mouseX, double mouseY) {
        return ScreenHover.getHoveredItem(this, mouseX, mouseY);
    }

    public Rect2i getHoveredSlotRect(double mouseX, double mouseY) {
        return ScreenHover.getHoveredSlotRect(this, mouseX, mouseY);
    }

    // --- Rendering delegates ---

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Vanilla container screens darken the world behind the GUI in renderBackground();
        // the original NeoForge screen never called it, so replicate the standard behaviour.
        this.renderBackground(graphics);
        ItemStack carried = menu.getCarried();
        if (visualRemotePreviewCarried != null) menu.setCarried(visualRemotePreviewCarried.copy());
        if (editingSection >= 0 && titleEditBox != null) {
            ScreenTitleEditing.updateTitleEditBoxRect(this, editingSection);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (visualRemotePreviewCarried != null) menu.setCarried(carried);
        ScreenRemoteRendering.renderOverlays(this, graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ScreenRemoteRendering.renderBg(this, graphics, partialTick, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        ScreenRemoteRendering.renderLabels(this, graphics, mouseX, mouseY);
    }

    // Slot tooltips are rendered by this screen because BIG relocates static slots.
    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    // --- Accessors for the package-private helpers (inherited protected fields) ---

    final Font font() { return font; }
    final Minecraft mc() { return minecraft; }
    final StorageManagerGUIMenu menu() { return menu; }
    final int left() { return leftPos; }
    final int top() { return topPos; }
    final int titleX() { return titleLabelX; }
    final int titleY() { return titleLabelY; }
    final int imageW() { return imageWidth; }
    final int imageH() { return imageHeight; }
    final Component titleComp() { return title; }

    // --- Shared small helpers ---

    final int remoteSlotLimit(long slotKey, ItemStack stack) {
        return remoteSlotLimits.getOrDefault(slotKey, stack.getMaxStackSize());
    }

    final boolean isInside(TerminalScreenLayout.Rect rect, double mouseX, double mouseY) {
        return mouseX >= leftPos + rect.left() && mouseX < leftPos + rect.right() + 1
                && mouseY >= topPos + rect.top() && mouseY < topPos + rect.bottom() + 1;
    }

    final boolean pointHit(TerminalScreenLayout.Point point, double x, double y) {
        return x >= point.x() && x < point.x() + 18 && y >= point.y() && y < point.y() + 18;
    }

    final boolean isPointInside(TerminalScreenLayout.Point point, int size, double mouseX, double mouseY) {
        return mouseX >= leftPos + point.x() && mouseX < leftPos + point.x() + size
                && mouseY >= topPos + point.y() && mouseY < topPos + point.y() + size;
    }

    final long key(int section, int slot) {
        return ((long) section << 32) | (slot & 0xFFFFFFFFL);
    }

    final int sectionHeight(int slotCount) {
        int rows = Math.max(1, (slotCount + 8) / 9);
        return 12 + rows * SLOT_SIZE + 2 + 4;
    }

    static final class TitleScrollAnimation {
        long startedAtTick = -1L;
    }

    record SectionButtonHit(int section, int kind) { }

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
}
