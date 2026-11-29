package net.interplay.simplestoragemanager.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.function.Supplier;

/** C→S: dismisses a green replacement notice for one connected inventory. */
public record TerminalNoticeDismissPayload(String dimension, BlockPos pos) {
    public static void encode(TerminalNoticeDismissPayload message, FriendlyByteBuf buffer) {
        buffer.writeUtf(message.dimension(), 32767);
        buffer.writeBlockPos(message.pos());
    }

    public static TerminalNoticeDismissPayload decode(FriendlyByteBuf buffer) {
        return new TerminalNoticeDismissPayload(buffer.readUtf(32767), buffer.readBlockPos());
    }

    public static void handle(TerminalNoticeDismissPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.dismissNotice(player, message));
        }
    }

    public static void register() {
        ModMessages.register(TerminalNoticeDismissPayload.class,
                TerminalNoticeDismissPayload::encode, TerminalNoticeDismissPayload::decode,
                TerminalNoticeDismissPayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
