package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.function.Supplier;

/** C→S: renames one connected inventory section. */
public record TerminalRenamePayload(int section, String name) {
    public static void encode(TerminalRenamePayload message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.section());
        buffer.writeUtf(message.name(), 32767);
    }

    public static TerminalRenamePayload decode(FriendlyByteBuf buffer) {
        return new TerminalRenamePayload(buffer.readVarInt(), buffer.readUtf(32767));
    }

    public static void handle(TerminalRenamePayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.handleRename(player, message));
        }
    }

    public static void register() {
        ModMessages.register(TerminalRenamePayload.class,
                TerminalRenamePayload::encode, TerminalRenamePayload::decode,
                TerminalRenamePayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
