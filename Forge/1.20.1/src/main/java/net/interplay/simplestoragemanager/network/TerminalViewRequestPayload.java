package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.function.Supplier;

/** C→S: search/scroll request from the terminal screen. */
public record TerminalViewRequestPayload(String search, int scrollOffset, boolean big) {
    public static void encode(TerminalViewRequestPayload message, FriendlyByteBuf buffer) {
        buffer.writeUtf(message.search(), 32767);
        buffer.writeVarInt(message.scrollOffset());
        buffer.writeBoolean(message.big());
    }

    public static TerminalViewRequestPayload decode(FriendlyByteBuf buffer) {
        return new TerminalViewRequestPayload(buffer.readUtf(32767), buffer.readVarInt(), buffer.readBoolean());
    }

    public static void handle(TerminalViewRequestPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.handleViewRequest(message));
        }
    }

    public static void register() {
        ModMessages.register(TerminalViewRequestPayload.class,
                TerminalViewRequestPayload::encode, TerminalViewRequestPayload::decode,
                TerminalViewRequestPayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
