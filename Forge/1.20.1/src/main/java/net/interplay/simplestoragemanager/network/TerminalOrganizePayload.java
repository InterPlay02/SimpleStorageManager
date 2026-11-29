package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.function.Supplier;

/** C→S request to auto-organize one connected inventory section. */
public record TerminalOrganizePayload(int section, int option) {
    public static void encode(TerminalOrganizePayload message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.section());
        buffer.writeVarInt(message.option());
    }

    public static TerminalOrganizePayload decode(FriendlyByteBuf buffer) {
        return new TerminalOrganizePayload(buffer.readVarInt(), buffer.readVarInt());
    }

    public static void handle(TerminalOrganizePayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.handleOrganize(player, message.section(), message.option()));
        }
    }

    public static void register() {
        ModMessages.register(TerminalOrganizePayload.class,
                TerminalOrganizePayload::encode, TerminalOrganizePayload::decode,
                TerminalOrganizePayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
