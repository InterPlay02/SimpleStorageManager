package net.interplay.simplestoragemanager.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;

import java.util.Comparator;
import java.util.function.Supplier;

/** Server-authoritative Shift+Delete pin/unpin request. */
public record PinnedTerminalActionMessage(boolean offhand) {
    public static void register() {
        ModMessages.register(PinnedTerminalActionMessage.class,
                (message, buffer) -> buffer.writeBoolean(message.offhand),
                buffer -> new PinnedTerminalActionMessage(buffer.readBoolean()),
                PinnedTerminalActionMessage::handle, NetworkDirection.PLAY_TO_SERVER);
    }

    private static void handle(PinnedTerminalActionMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player != null) context.enqueueWork(() -> perform(player, message));
        context.setPacketHandled(true);
    }

    private static void perform(ServerPlayer player, PinnedTerminalActionMessage message) {
        if (!player.isShiftKeyDown()) return;
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(6.0D));
        AABB search = player.getBoundingBox().expandTowards(player.getLookAngle().scale(6.0D)).inflate(1.0D);
        PinnedTerminalEntity target = player.level().getEntitiesOfClass(PinnedTerminalEntity.class, search,
                        entity -> entity.getBoundingBox().clip(start, end).isPresent())
                .stream().min(Comparator.comparingDouble(entity -> entity.getBoundingBox().clip(start, end)
                        .map(point -> point.distanceToSqr(start)).orElse(Double.MAX_VALUE))).orElse(null);
        if (target != null) {
            if (player.mayInteract(player.level(), target.getPos())) target.unpinAndDrop();
            return;
        }
        InteractionHand hand = message.offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) return;
        HitResult hit = player.pick(6.0D, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK
                || !player.mayInteract(player.level(), blockHit.getBlockPos())) return;
        BlockPos blockPos = blockHit.getBlockPos();
        // Vanilla HangingEntityItem: attach on the clicked face of the hit block.
        Direction face = blockHit.getDirection();
        PinnedTerminalEntity.place(player.serverLevel(), blockPos, face, player, held);
    }
}
