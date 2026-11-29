package net.interplay.simplestoragemanager.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.world.inventory.StorageManagerGUIMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** C→S request to save the item filter being edited for one connected inventory section. */
public record TerminalFilterSavePayload(int section, int mode, List<ItemStack> items) {
    public TerminalFilterSavePayload {
        items = List.copyOf(items);
        mode = Math.max(0, Math.min(1, mode));
    }

    public static void encode(TerminalFilterSavePayload message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.section());
        buffer.writeVarInt(message.mode());
        buffer.writeVarInt(message.items().size());
        for (ItemStack stack : message.items()) {
            TerminalViewPayload.writeStack(buffer, stack);
        }
    }

    public static TerminalFilterSavePayload decode(FriendlyByteBuf buffer) {
        int section = buffer.readVarInt();
        int mode = buffer.readVarInt();
        int size = buffer.readVarInt();
        List<ItemStack> items = new ArrayList<>(Math.max(0, Math.min(size, 4096)));
        for (int i = 0; i < size; i++) {
            items.add(TerminalViewPayload.readStack(buffer));
        }
        return new TerminalFilterSavePayload(section, mode, items);
    }

    public static void handle(TerminalFilterSavePayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player != null
                && player.containerMenu instanceof StorageManagerGUIMenu menu) {
            context.enqueueWork(() -> menu.handleFilterSave(player, message));
        }
    }

    /** 0 = allow, 1 = deny. */
    public boolean isAllow() {
        return mode() == 0;
    }

    public static void register() {
        ModMessages.register(TerminalFilterSavePayload.class,
                TerminalFilterSavePayload::encode, TerminalFilterSavePayload::decode,
                TerminalFilterSavePayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
