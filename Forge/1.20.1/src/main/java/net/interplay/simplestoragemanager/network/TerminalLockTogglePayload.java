package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.function.Supplier;

/** C→S: intention to toggle the connected inventories' lock. Empty body (unit payload). */
public record TerminalLockTogglePayload() {
    public static void encode(TerminalLockTogglePayload message, FriendlyByteBuf buffer) {
        // Empty packet.
    }

    public static TerminalLockTogglePayload decode(FriendlyByteBuf buffer) {
        return new TerminalLockTogglePayload();
    }

    public static void handle(TerminalLockTogglePayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.toggleInventoryLock(player));
        }
    }

    public static void register() {
        ModMessages.register(TerminalLockTogglePayload.class,
                TerminalLockTogglePayload::encode, TerminalLockTogglePayload::decode,
                TerminalLockTogglePayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
