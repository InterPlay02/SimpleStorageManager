package net.interplay.simplestoragemanager.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Comparator;

@EventBusSubscriber
public record PinnedTerminalActionPayload(boolean offhand) implements CustomPacketPayload {
    public static final Type<PinnedTerminalActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SimplestoragemanagerMod.MODID, "pinned_terminal_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PinnedTerminalActionPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, PinnedTerminalActionPayload::offhand, PinnedTerminalActionPayload::new);
    @Override public Type<PinnedTerminalActionPayload> type() { return TYPE; }

    public static void handle(PinnedTerminalActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        context.enqueueWork(() -> perform(player, payload));
    }

    private static void perform(ServerPlayer player, PinnedTerminalActionPayload payload) {
        if (!player.isShiftKeyDown()) return;
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(6.0D));
        AABB search = player.getBoundingBox().expandTowards(player.getLookAngle().scale(6.0D)).inflate(1.0D);
        // Only the terminal actually under the crosshair: raycast against each candidate's
        // bounding box and take the closest hit point along the look ray.
        PinnedTerminalEntity target = player.serverLevel().getEntitiesOfClass(PinnedTerminalEntity.class, search,
                        entity -> entity.getBoundingBox().clip(start, end).isPresent())
                .stream().min(Comparator.comparingDouble(entity -> entity.getBoundingBox().clip(start, end)
                        .map(point -> point.distanceToSqr(start)).orElse(Double.MAX_VALUE))).orElse(null);
        if (target != null) {
            if (player.mayInteract(player.serverLevel(), target.getPos())) target.unpinAndDrop();
            return;
        }
        InteractionHand hand = payload.offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) return;
        HitResult hit = player.pick(6.0D, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK
                || !player.mayInteract(player.serverLevel(), blockHit.getBlockPos())) return;
        BlockPos blockPos = blockHit.getBlockPos();
        // Vanilla HangingEntityItem: attach on the clicked face of the hit block.
        Direction face = blockHit.getDirection();
        PinnedTerminalEntity.place(player.serverLevel(), blockPos, face, player, held);
    }

    @SubscribeEvent public static void register(FMLCommonSetupEvent event) {
        SimplestoragemanagerMod.addNetworkMessage(TYPE, STREAM_CODEC, PinnedTerminalActionPayload::handle);
    }
}
