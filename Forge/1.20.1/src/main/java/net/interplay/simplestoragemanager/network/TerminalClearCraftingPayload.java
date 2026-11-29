package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.function.Supplier;

/** C→S: intention to clear the crafting grid. Empty body (unit payload). */
public record TerminalClearCraftingPayload() {
    public static void encode(TerminalClearCraftingPayload message, FriendlyByteBuf buffer) {
        // Empty packet.
    }

    public static TerminalClearCraftingPayload decode(FriendlyByteBuf buffer) {
        return new TerminalClearCraftingPayload();
    }

    public static void handle(TerminalClearCraftingPayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.clearCraftingGrid(player));
        }
    }

    public static void register() {
        ModMessages.register(TerminalClearCraftingPayload.class,
                TerminalClearCraftingPayload::encode, TerminalClearCraftingPayload::decode,
                TerminalClearCraftingPayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
