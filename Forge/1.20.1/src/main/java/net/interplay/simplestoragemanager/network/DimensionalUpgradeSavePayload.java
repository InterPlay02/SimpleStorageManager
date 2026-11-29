package net.interplay.simplestoragemanager.network;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import net.interplay.simplestoragemanager.data.TerminalDataComponents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.logic.UpgradeAccessRules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** C→S: saves the selected dimensions onto the held dimensional infinity upgrade. */
public record DimensionalUpgradeSavePayload(List<String> selected, boolean offhand) {
    public DimensionalUpgradeSavePayload {
        selected = List.copyOf(selected);
    }

    public static void encode(DimensionalUpgradeSavePayload message, FriendlyByteBuf buffer) {
        buffer.writeVarInt(message.selected().size());
        for (String dimension : message.selected()) {
            buffer.writeUtf(dimension);
        }
        buffer.writeBoolean(message.offhand());
    }

    public static DimensionalUpgradeSavePayload decode(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        List<String> selected = new ArrayList<>(Math.max(0, Math.min(size, 1024)));
        for (int i = 0; i < size; i++) {
            selected.add(buffer.readUtf());
        }
        return new DimensionalUpgradeSavePayload(selected, buffer.readBoolean());
    }

    public static void handle(DimensionalUpgradeSavePayload message, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.setPacketHandled(true);
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }
        context.enqueueWork(() -> {
            InteractionHand hand = message.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack stack = player.getItemInHand(hand);
            boolean valid = stack.is(SimplestoragemanagerModItems.DIMENSIONAL_INFINITY_UPGRADE.get());
            Set<String> registered = new HashSet<>();
            player.level().registryAccess().registryOrThrow(Registries.DIMENSION).keySet()
                    .forEach(key -> registered.add(key.toString()));
            valid &= UpgradeAccessRules.isValidSelection(message.selected(), registered);
            if (valid) {
                TerminalDataComponents.setDimensionSelection(stack, message.selected());
                player.getInventory().setChanged();
            }
            ModMessages.sendToPlayer(player, new DimensionalUpgradeSaveResultPayload(valid));
        });
    }

    public static void register() {
        ModMessages.register(DimensionalUpgradeSavePayload.class,
                DimensionalUpgradeSavePayload::encode, DimensionalUpgradeSavePayload::decode,
                DimensionalUpgradeSavePayload::handle, NetworkDirection.PLAY_TO_SERVER);
    }
}
