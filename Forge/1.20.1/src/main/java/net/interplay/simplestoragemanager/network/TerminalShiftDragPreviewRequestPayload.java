package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** C→S: requests a cumulative shift-drag preview from the server. */
public record TerminalShiftDragPreviewRequestPayload(long requestId, List<Integer> menuSlots) {
    public TerminalShiftDragPreviewRequestPayload {
        menuSlots = List.copyOf(menuSlots);
    }

    public static void encode(TerminalShiftDragPreviewRequestPayload message, FriendlyByteBuf buffer) {
        buffer.writeVarLong(message.requestId());
        buffer.writeVarInt(message.menuSlots().size());
        for (int slot : message.menuSlots()) {
            buffer.writeVarInt(slot);
        }
    }

    public static TerminalShiftDragPreviewRequestPayload decode(FriendlyByteBuf buffer) {
        long requestId = buffer.readVarLong();
        int size = buffer.readVarInt();
        List<Integer> menuSlots = new ArrayList<>(Math.max(0, Math.min(size, 4096)));
        for (int i = 0; i < size; i++) {
            menuSlots.add(buffer.readVarInt());
        }
        return new TerminalShiftDragPreviewRequestPayload(requestId, menuSlots);
    }

    public static void handle(TerminalShiftDragPreviewRequestPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.handleShiftDragPreview(player, message));
        }
    }

    public static void register() {
        ModMessages.register(TerminalShiftDragPreviewRequestPayload.class,
                TerminalShiftDragPreviewRequestPayload::encode, TerminalShiftDragPreviewRequestPayload::decode,
                TerminalShiftDragPreviewRequestPayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
