package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Carries click and drag targets to the server for authoritative inventory mutation. */
public record TerminalStorageClickPayload(int section, int slot, int button, boolean shift,
                                          List<SlotTarget> dragTargets, List<Integer> menuDragSlots,
                                          long operationSequence, long shiftDragPreviewRequestId) {
    public TerminalStorageClickPayload(int section, int slot, int button, boolean shift) {
        this(section, slot, button, shift, List.of(), List.of(), 0, 0);
    }

    public TerminalStorageClickPayload(int section, int slot, int button, boolean shift,
                                       List<SlotTarget> dragTargets) {
        this(section, slot, button, shift, dragTargets, List.of(), 0, 0);
    }

    public TerminalStorageClickPayload(int section, int slot, int button, boolean shift,
                                       List<SlotTarget> dragTargets, List<Integer> menuDragSlots) {
        this(section, slot, button, shift, dragTargets, menuDragSlots, 0, 0);
    }

    public TerminalStorageClickPayload(int section, int slot, int button, boolean shift,
                                       List<SlotTarget> dragTargets, List<Integer> menuDragSlots,
                                       long operationSequence) {
        this(section, slot, button, shift, dragTargets, menuDragSlots, operationSequence, 0);
    }

    public TerminalStorageClickPayload {
        dragTargets = List.copyOf(dragTargets);
        menuDragSlots = List.copyOf(menuDragSlots);
    }

    public static void encode(TerminalStorageClickPayload message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.section());
        buffer.writeVarInt(message.slot());
        buffer.writeVarInt(message.button());
        buffer.writeBoolean(message.shift());
        buffer.writeVarInt(message.dragTargets().size());
        for (SlotTarget target : message.dragTargets()) {
            buffer.writeVarInt(target.section());
            buffer.writeVarInt(target.slot());
        }
        buffer.writeVarInt(message.menuDragSlots().size());
        for (int index : message.menuDragSlots()) {
            buffer.writeVarInt(index);
        }
        buffer.writeVarLong(message.operationSequence());
        buffer.writeVarLong(message.shiftDragPreviewRequestId());
    }

    public static TerminalStorageClickPayload decode(FriendlyByteBuf buffer) {
        int section = buffer.readVarInt();
        int slot = buffer.readVarInt();
        int button = buffer.readVarInt();
        boolean shift = buffer.readBoolean();
        int targets = buffer.readVarInt();
        List<SlotTarget> dragTargets = new ArrayList<>(Math.max(0, Math.min(targets, 4096)));
        for (int i = 0; i < targets; i++) {
            dragTargets.add(new SlotTarget(buffer.readVarInt(), buffer.readVarInt()));
        }
        int menuSlots = buffer.readVarInt();
        List<Integer> menuDragSlots = new ArrayList<>(Math.max(0, Math.min(menuSlots, 4096)));
        for (int i = 0; i < menuSlots; i++) {
            menuDragSlots.add(buffer.readVarInt());
        }
        long operationSequence = buffer.readVarLong();
        long shiftDragPreviewRequestId = buffer.readVarLong();
        return new TerminalStorageClickPayload(section, slot, button, shift, dragTargets, menuDragSlots,
                operationSequence, shiftDragPreviewRequestId);
    }

    public static void handle(TerminalStorageClickPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.handleStorageClick(player, message));
        }
    }

    public static void register() {
        ModMessages.register(TerminalStorageClickPayload.class,
                TerminalStorageClickPayload::encode, TerminalStorageClickPayload::decode,
                TerminalStorageClickPayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }

    public record SlotTarget(int section, int slot) { }
}
