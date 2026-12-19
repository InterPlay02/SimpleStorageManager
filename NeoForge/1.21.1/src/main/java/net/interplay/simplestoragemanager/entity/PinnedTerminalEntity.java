package net.interplay.simplestoragemanager.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.interplay.simplestoragemanager.event.TerminalInteractionEvents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModEntities;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;

/** Frameless item-frame-style terminal attachment for NeoForge 1.21.1. */
public final class PinnedTerminalEntity extends HangingEntity {
    private static final EntityDataAccessor<ItemStack> DATA_STACK =
            SynchedEntityData.defineId(PinnedTerminalEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> DATA_PIN_YAW =
            SynchedEntityData.defineId(PinnedTerminalEntity.class, EntityDataSerializers.INT);
    private boolean dropped;
    private ItemStack lastSyncedStack = ItemStack.EMPTY;

    public PinnedTerminalEntity(EntityType<? extends PinnedTerminalEntity> type, Level level) { super(type, level); }
    public PinnedTerminalEntity(EntityType<? extends PinnedTerminalEntity> type, Level level, BlockPos pos) { super(type, level, pos); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STACK, ItemStack.EMPTY);
        builder.define(DATA_PIN_YAW, 0);
    }

    /** In-plane yaw (degrees) for floor/ceiling attachments; the item's top points along the player's horizontal facing. */
    public int getPinYaw() { return entityData.get(DATA_PIN_YAW); }
    public void setPinYaw(int yaw) { entityData.set(DATA_PIN_YAW, yaw); }

    public static int pinYawFor(Direction face, Direction horizontal) {
        if (!face.getAxis().isVertical()) return 0;
        if (face == Direction.UP) {
            return switch (horizontal) {
                case NORTH -> 0;
                case EAST -> -90;
                case SOUTH -> 180;
                default -> 90;
            };
        }
        // Ceiling is inverted relative to the floor: the same yaw value points the item's
        // top the opposite way, so the top ends up opposite the player's facing.
        return switch (horizontal) {
            case NORTH -> 0;
            case EAST -> -90;
            case SOUTH -> 180;
            default -> 90;
        };
    }

    public ItemStack getPinnedStack() { return entityData.get(DATA_STACK); }
    public void setPinnedStack(ItemStack stack) {
        ItemStack copy = stack == null ? ItemStack.EMPTY : stack.copy();
        entityData.set(DATA_STACK, copy);
        lastSyncedStack = copy.copy();
    }
    public void syncPinnedStack() {
        ItemStack current = getPinnedStack();
        if (ItemStack.matches(lastSyncedStack, current)) return;
        ItemStack copy = current.copy();
        entityData.set(DATA_STACK, copy);
        lastSyncedStack = copy.copy();
    }

    @Override protected void setDirection(Direction face) {
        direction = face;
        if (face.getAxis().isHorizontal()) {
            setXRot(0.0F);
            setYRot(face.get2DDataValue() * 90.0F);
        } else {
            setXRot(face == Direction.UP ? -90.0F : 90.0F);
            setYRot(0.0F);
        }
        xRotO = getXRot();
        yRotO = getYRot();
        recalculateBoundingBox();
    }

    @Override public boolean survives() {
        BlockPos supportPos = getPos().relative(getDirection().getOpposite());
        if (!level().isLoaded(supportPos)) return false;
        BlockState state = level().getBlockState(supportPos);
        if (!state.isFaceSturdy(level(), supportPos, getDirection(), SupportType.FULL)) return false;
        for (Entity other : level().getEntities(this, getBoundingBox().inflate(0.05))) {
            if (other instanceof HangingEntity) return false;
        }
        return true;
    }

    public static boolean place(net.minecraft.server.level.ServerLevel level, BlockPos supportPos,
                                Direction face, Player player, ItemStack held) {
        if (held.isEmpty() || !held.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) return false;
        PinnedTerminalEntity pinned = new PinnedTerminalEntity(SimplestoragemanagerModEntities.PINNED_TERMINAL.get(),
                level, supportPos.relative(face));
        pinned.setDirection(face);
        pinned.setPinYaw(pinYawFor(face, player.getDirection()));
        pinned.setPinnedStack(held.copyWithCount(1));
        if (!pinned.survives() || !level.addFreshEntity(pinned)) {
            pinned.discard();
            return false;
        }
        held.shrink(1);
        pinned.playPlacementSound();
        return true;
    }

    // Vanilla ItemFrame spawn handling: the attachment pos + facing travel in the packet data.
    // Without this the client entity keeps the default SOUTH facing and recalculates its
    // bounding box from it, which shifts/rotates the rendered item per intended direction.
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
        return new ClientboundAddEntityPacket(this, this.direction.get3DDataValue(), this.getPos());
    }

    @Override public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDirection(Direction.from3DDataValue(packet.getData()));
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (!getPinnedStack().is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            if (!mayInteract(serverPlayer.level(), getPos())) return InteractionResult.PASS;
            TerminalInteractionEvents.openPinnedTerminal(serverPlayer, this);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Facing", getDirection().get3DDataValue());
        tag.putInt("PinYaw", getPinYaw());
        ItemStack stack = getPinnedStack();
        if (!stack.isEmpty()) tag.put("Item", stack.save(level().registryAccess()));
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Facing")) setDirection(Direction.from3DDataValue(tag.getInt("Facing")));
        if (tag.contains("PinYaw")) setPinYaw(tag.getInt("PinYaw"));
        if (tag.contains("Item", CompoundTag.TAG_COMPOUND)) {
            setPinnedStack(ItemStack.parseOptional(level().registryAccess(), tag.getCompound("Item")));
        }
    }

    @Override public void dropItem(Entity breaker) {
        if (dropped || level().isClientSide) return;
        dropped = true;
        ItemStack stack = getPinnedStack().copy();
        if (!stack.isEmpty()) spawnAtLocation(stack, 0.5F);
    }

    public void unpinAndDrop() {
        if (isRemoved()) return;
        dropItem(null);
        discard();
    }

    @Override public void playPlacementSound() { playSound(SoundEvents.ITEM_FRAME_PLACE, 1.0F, 1.0F); }

    @Override protected AABB calculateBoundingBox(BlockPos pos, Direction face) {
        // Vanilla ItemFrame: Vec3.atCenterOf(pos).relative(direction, -0.46875) — pos is already
        // the neighbour block in the face direction, so the centre sits just outside the support face.
        Vec3 center = Vec3.atCenterOf(pos).relative(face, -0.46875D);
        return new AABB(center.x - 0.2125D, center.y - 0.2125D, center.z - 0.2125D,
                center.x + 0.2125D, center.y + 0.2125D, center.z + 0.2125D);
    }
}
