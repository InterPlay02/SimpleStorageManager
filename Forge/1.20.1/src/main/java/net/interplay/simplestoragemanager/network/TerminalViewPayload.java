package net.interplay.simplestoragemanager.network;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.access.ConnectionStatus;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;
import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Server snapshot for terminal layout, remote slots, origin previews and operation reconciliation.
 * The custom stack codec writes the count separately from the item NBT so modded slots holding
 * more than 64 (or 99) items keep their exact count, exactly like the 1.21.1 original.
 */
public record TerminalViewPayload(boolean big, int scrollOffset, int maxScroll,
                                  List<Section> sections, List<VisibleSlot> visibleSlots,
                                  List<Notice> notices, boolean locked,
                                  List<OriginTarget> originTargets, long operationSequence,
                                  List<PlayerSlot> playerSlots,
                                  boolean canMutateInventories, boolean advanced, Component ownerName) {
    public static void encode(TerminalViewPayload message, FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.big());
        buffer.writeVarInt(message.scrollOffset());
        buffer.writeVarInt(message.maxScroll());
        writeSections(buffer, message.sections());
        writeVisibleSlots(buffer, message.visibleSlots());
        writeNotices(buffer, message.notices());
        buffer.writeBoolean(message.locked());
        writeOriginTargets(buffer, message.originTargets());
        buffer.writeVarLong(message.operationSequence());
        writePlayerSlots(buffer, message.playerSlots());
        buffer.writeBoolean(message.canMutateInventories());
        buffer.writeBoolean(message.advanced());
        buffer.writeComponent(message.ownerName() == null ? Component.empty() : message.ownerName());
    }

    public static TerminalViewPayload decode(FriendlyByteBuf buffer) {
        boolean big = buffer.readBoolean();
        int scrollOffset = buffer.readVarInt();
        int maxScroll = buffer.readVarInt();
        List<Section> sections = readSections(buffer);
        List<VisibleSlot> visibleSlots = readVisibleSlots(buffer);
        List<Notice> notices = readNotices(buffer);
        boolean locked = buffer.readBoolean();
        List<OriginTarget> originTargets = readOriginTargets(buffer);
        long operationSequence = buffer.readVarLong();
        List<PlayerSlot> playerSlots = readPlayerSlots(buffer);
        boolean canMutateInventories = buffer.readBoolean();
        boolean advanced = buffer.readBoolean();
        Component ownerName = buffer.readComponent();
        return new TerminalViewPayload(big, scrollOffset, maxScroll, sections, visibleSlots, notices, locked,
                originTargets, operationSequence, playerSlots, canMutateInventories, advanced, ownerName);
    }

    /* ---------------- stack codec (count kept out of the NBT) ---------------- */

    static void writeStack(FriendlyByteBuf buffer, ItemStack stack) {
        int count = stack.isEmpty() ? 0 : stack.getCount();
        buffer.writeVarInt(count);
        if (count > 0) {
            // save(new CompoundTag()) writes the FULL tag, including the terminal NBT.
            buffer.writeNbt(stack.copyWithCount(1).save(new CompoundTag()));
        }
    }

    static ItemStack readStack(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count <= 0) return ItemStack.EMPTY;
        CompoundTag tag = buffer.readNbt();
        if (tag == null) return ItemStack.EMPTY;
        ItemStack stack = ItemStack.of(tag);
        if (!stack.isEmpty()) stack.setCount(count);
        return stack;
    }

    /* ---------------- nested codecs (shared with the other payloads) ---------------- */

    static void writeSections(FriendlyByteBuf buffer, List<Section> sections) {
        buffer.writeVarInt(sections.size());
        for (Section section : sections) {
            buffer.writeComponent(section.label() == null ? Component.empty() : section.label());
            buffer.writeUtf(section.coordinate(), 128);
            buffer.writeVarInt(section.status());
            buffer.writeVarInt(section.slotCount());
            buffer.writeVarInt(section.filterItems().size());
            for (ItemStack stack : section.filterItems()) {
                writeStack(buffer, stack);
            }
            buffer.writeVarInt(section.filterMode());
            buffer.writeBoolean(section.searchResults());
        }
    }

    static List<Section> readSections(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<Section> sections = new ArrayList<>(Math.max(0, Math.min(size, 4096)));
        for (int i = 0; i < size; i++) {
            Component label = buffer.readComponent();
            String coordinate = buffer.readUtf(128);
            int status = buffer.readVarInt();
            int slotCount = buffer.readVarInt();
            int filters = buffer.readVarInt();
            List<ItemStack> filterItems = new ArrayList<>(Math.max(0, Math.min(filters, 4096)));
            for (int j = 0; j < filters; j++) {
                filterItems.add(readStack(buffer));
            }
            int filterMode = buffer.readVarInt();
            boolean searchResults = buffer.readBoolean();
            sections.add(new Section(label, coordinate, status, slotCount, filterItems, filterMode, searchResults));
        }
        return sections;
    }

    public static void writeVisibleSlots(FriendlyByteBuf buffer, List<VisibleSlot> slots) {
        buffer.writeVarInt(slots.size());
        for (VisibleSlot slot : slots) {
            buffer.writeVarInt(slot.section());
            buffer.writeVarInt(slot.slot());
            writeStack(buffer, slot.stack());
            buffer.writeVarInt(slot.slotLimit());
            buffer.writeUUID(slot.connectionId());
            buffer.writeVarInt(slot.storageSlot());
        }
    }

    public static List<VisibleSlot> readVisibleSlots(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<VisibleSlot> slots = new ArrayList<>(Math.max(0, Math.min(size, 8192)));
        for (int i = 0; i < size; i++) {
            int section = buffer.readVarInt();
            int slot = buffer.readVarInt();
            ItemStack stack = readStack(buffer);
            int slotLimit = buffer.readVarInt();
            UUID connectionId = buffer.readUUID();
            int storageSlot = buffer.readVarInt();
            slots.add(new VisibleSlot(section, slot, stack, slotLimit, connectionId, storageSlot));
        }
        return slots;
    }

    static void writeNotices(FriendlyByteBuf buffer, List<Notice> notices) {
        buffer.writeVarInt(notices.size());
        for (Notice notice : notices) {
            buffer.writeUtf(notice.dimension(), 32767);
            buffer.writeBlockPos(notice.pos());
            buffer.writeVarInt(notice.sectionIndex());
            buffer.writeVarInt(notice.slotCount());
        }
    }

    static List<Notice> readNotices(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<Notice> notices = new ArrayList<>(Math.max(0, Math.min(size, 4096)));
        for (int i = 0; i < size; i++) {
            String dimension = buffer.readUtf(32767);
            BlockPos pos = buffer.readBlockPos();
            int sectionIndex = buffer.readVarInt();
            int slotCount = buffer.readVarInt();
            notices.add(new Notice(dimension, pos, sectionIndex, slotCount));
        }
        return notices;
    }

    static void writeOriginTargets(FriendlyByteBuf buffer, List<OriginTarget> targets) {
        buffer.writeVarInt(targets.size());
        for (OriginTarget target : targets) {
            buffer.writeVarInt(target.section());
            buffer.writeVarInt(target.slot());
            writeStack(buffer, target.item());
            buffer.writeVarInt(target.count());
            buffer.writeVarInt(target.slotLimit());
        }
    }

    static List<OriginTarget> readOriginTargets(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<OriginTarget> targets = new ArrayList<>(Math.max(0, Math.min(size, 4096)));
        for (int i = 0; i < size; i++) {
            int section = buffer.readVarInt();
            int slot = buffer.readVarInt();
            ItemStack item = readStack(buffer);
            int count = buffer.readVarInt();
            int slotLimit = buffer.readVarInt();
            targets.add(new OriginTarget(section, slot, item, count, slotLimit));
        }
        return targets;
    }

    static void writePlayerSlots(FriendlyByteBuf buffer, List<PlayerSlot> slots) {
        buffer.writeVarInt(slots.size());
        for (PlayerSlot slot : slots) {
            buffer.writeVarInt(slot.slot());
            writeStack(buffer, slot.stack());
        }
    }

    static List<PlayerSlot> readPlayerSlots(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<PlayerSlot> slots = new ArrayList<>(Math.max(0, Math.min(size, 256)));
        for (int i = 0; i < size; i++) {
            int slot = buffer.readVarInt();
            ItemStack stack = readStack(buffer);
            slots.add(new PlayerSlot(slot, stack));
        }
        return slots;
    }

    /* ---------------- canonical / convenience constructors (unchanged) ---------------- */

    public TerminalViewPayload(boolean big, int scrollOffset, int maxScroll, List<Section> sections,
                               List<VisibleSlot> visibleSlots, List<Notice> notices) {
        this(big, scrollOffset, maxScroll, sections, visibleSlots, notices, false,
                List.of(), 0, List.of(), false, false, Component.empty());
    }

    public TerminalViewPayload(boolean big, int scrollOffset, int maxScroll, List<Section> sections,
                               List<VisibleSlot> visibleSlots, List<Notice> notices, boolean locked) {
        this(big, scrollOffset, maxScroll, sections, visibleSlots, notices, locked,
                List.of(), 0, List.of(), false, false, Component.empty());
    }

    public TerminalViewPayload(boolean big, int scrollOffset, int maxScroll, List<Section> sections,
                               List<VisibleSlot> visibleSlots, List<Notice> notices, boolean locked,
                               List<OriginTarget> originTargets) {
        this(big, scrollOffset, maxScroll, sections, visibleSlots, notices, locked,
                originTargets, 0, List.of(), false, false, Component.empty());
    }

    public TerminalViewPayload(boolean big, int scrollOffset, int maxScroll, List<Section> sections,
                               List<VisibleSlot> visibleSlots, List<Notice> notices, boolean locked,
                               List<OriginTarget> originTargets, long operationSequence,
                               List<PlayerSlot> playerSlots) {
        this(big, scrollOffset, maxScroll, sections, visibleSlots, notices, locked,
                originTargets, operationSequence, playerSlots, false, false, Component.empty());
    }

    public TerminalViewPayload {
        ownerName = ownerName == null ? Component.empty() : ownerName;
        sections = List.copyOf(sections);
        visibleSlots = visibleSlots.stream()
                .filter(slot -> slot != null && slot.stack() != null)
                .map(slot -> new VisibleSlot(slot.section(), slot.slot(), slot.stack().copy(), slot.slotLimit(),
                        slot.connectionId(), slot.storageSlot()))
                .toList();
        notices = List.copyOf(notices);
        originTargets = List.copyOf(originTargets);
        playerSlots = playerSlots.stream()
                .filter(slot -> slot != null && slot.stack() != null)
                .map(slot -> new PlayerSlot(slot.slot(), slot.stack().copy()))
                .toList();
    }

    public static void handle(TerminalViewPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        if (!context.getDirection().getReceptionSide().isClient()) {
            return;
        }
        context.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> ClientPacketHandlers.applyView(message)));
    }

    public static void register() {
        ModMessages.register(TerminalViewPayload.class,
                TerminalViewPayload::encode, TerminalViewPayload::decode, TerminalViewPayload::handle,
                NetworkDirection.PLAY_TO_CLIENT);
    }

    public record Section(Component label, String coordinate, int status, int slotCount,
                          List<ItemStack> filterItems, int filterMode, boolean searchResults) {
        public Section(Component label, String coordinate, int status, int slotCount,
                       List<ItemStack> filterItems, int filterMode) {
            this(label, coordinate, status, slotCount, filterItems, filterMode, false);
        }

        public Section {
            filterItems = List.copyOf(filterItems.stream().map(ItemStack::copy).toList());
            filterMode = Math.max(0, Math.min(1, filterMode));
        }

        public ConnectionStatus connectionStatus() {
            ConnectionStatus[] values = ConnectionStatus.values();
            return status >= 0 && status < values.length ? values[status] : ConnectionStatus.BLOCK_REMOVED;
        }

        public boolean filterAllow() {
            return filterMode == 0;
        }
    }

    public record VisibleSlot(int section, int slot, ItemStack stack, int slotLimit,
                              UUID connectionId, int storageSlot) {
        private static final UUID NO_CONNECTION = new UUID(0L, 0L);

        public VisibleSlot(int section, int slot, ItemStack stack) {
            this(section, slot, stack, stack.getMaxStackSize(), NO_CONNECTION, slot);
        }

        public VisibleSlot(int section, int slot, ItemStack stack, int slotLimit) {
            this(section, slot, stack, slotLimit, NO_CONNECTION, slot);
        }

        public VisibleSlot {
            slotLimit = Math.max(0, slotLimit);
            connectionId = connectionId == null ? NO_CONNECTION : connectionId;
            storageSlot = Math.max(0, storageSlot);
        }
    }

    public record Notice(String dimension, BlockPos pos, int sectionIndex, int slotCount) { }

    public record OriginTarget(int section, int slot, ItemStack item, int count, int slotLimit) {
        public OriginTarget {
            item = item == null ? ItemStack.EMPTY : item.copyWithCount(1);
            count = Math.max(0, count);
            slotLimit = Math.max(0, slotLimit);
        }

        @Override
        public ItemStack item() {
            return item.copy();
        }
    }

    public record PlayerSlot(int slot, ItemStack stack) {
        public PlayerSlot {
            stack = stack == null ? ItemStack.EMPTY : stack.copy();
        }

        @Override
        public ItemStack stack() {
            return stack.copy();
        }
    }
}
