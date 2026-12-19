package net.interplay.simplestoragemanager.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import net.interplay.simplestoragemanager.event.TerminalInteractionEvents;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModItems;
import net.interplay.simplestoragemanager.init.SimplestoragemanagerModEntities;

import javax.annotation.Nullable;

/**
 * A Storage Manager pinned flat against a sturdy block face, like an item frame.
 *
 * <p>The held stack is kept in synched entity data and in NBT with all of its tags intact —
 * terminal id, tier, upgrades, dimension selection. No extra permissions are granted: opening
 * the GUI uses this very stack and ownership stays in {@code TerminalSavedData}.</p>
 */
public class PinnedTerminalEntity extends HangingEntity implements IEntityAdditionalSpawnData {
    private static final EntityDataAccessor<ItemStack> DATA_STACK =
            SynchedEntityData.defineId(PinnedTerminalEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> DATA_PIN_YAW =
            SynchedEntityData.defineId(PinnedTerminalEntity.class, EntityDataSerializers.INT);

    /** Guarantees that the pinned stack is dropped at most once. */
    private boolean dropped;
    private ItemStack lastSyncedStack = ItemStack.EMPTY;

    public PinnedTerminalEntity(EntityType<? extends PinnedTerminalEntity> type, Level level) {
        super(type, level);
    }

    public PinnedTerminalEntity(EntityType<? extends PinnedTerminalEntity> type, Level level, BlockPos pos) {
        super(type, level, pos);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STACK, ItemStack.EMPTY);
        this.entityData.define(DATA_PIN_YAW, 0);
    }

    /** In-plane yaw (degrees) for floor/ceiling attachments; the item's top points along the player's horizontal facing. */
    public int getPinYaw() { return this.entityData.get(DATA_PIN_YAW); }
    public void setPinYaw(int yaw) { this.entityData.set(DATA_PIN_YAW, yaw); }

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

    public ItemStack getPinnedStack() {
        return this.entityData.get(DATA_STACK);
    }

    public void setPinnedStack(ItemStack stack) {
        ItemStack copy = stack == null ? ItemStack.EMPTY : stack.copy();
        this.entityData.set(DATA_STACK, copy);
        this.lastSyncedStack = copy.copy();
    }

    public void syncPinnedStack() {
        ItemStack current = getPinnedStack();
        if (ItemStack.matches(lastSyncedStack, current)) return;
        ItemStack copy = current.copy();
        entityData.set(DATA_STACK, copy);
        lastSyncedStack = copy.copy();
    }

    public static boolean place(ServerLevel level, BlockPos supportPos, Direction face, Player player, ItemStack held) {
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

    /**
     * Unlike vanilla {@link HangingEntity#setDirection(Direction)}, vertical faces are allowed:
     * the renderer handles the extra rotation for floors/ceilings.
     */
    @Override
    public void setDirection(Direction face) {
        if (face == null) return;
        this.direction = face;
        if (face.getAxis().isHorizontal()) {
            this.setXRot(0.0F);
            this.setYRot((float) (face.get2DDataValue() * 90));
        } else {
            this.setXRot((float) (-90 * face.getAxisDirection().getStep()));
            this.setYRot(0.0F);
        }
        this.xRotO = this.getXRot();
        this.yRotO = this.getYRot();
        this.recalculateBoundingBox();
    }

    /** Only a full, flat support face can hold the terminal. */
    @Override
    public boolean survives() {
        BlockPos supportPos = this.getPos().relative(this.getDirection().getOpposite());
        if (!this.level().isLoaded(supportPos)) return false;
        BlockState supportState = this.level().getBlockState(supportPos);
        if (!supportState.isFaceSturdy(this.level(), supportPos, this.getDirection(), SupportType.FULL)) {
            return false;
        }
        for (Entity other : this.level().getEntities(this, this.getBoundingBox().inflate(0.05))) {
            if (other instanceof HangingEntity) return false;
        }
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = this.getPinnedStack();
        if (stack.isEmpty() || !stack.is(SimplestoragemanagerModItems.STORAGE_MANAGER.get())) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (!this.level().mayInteract(player, this.getPos())) return InteractionResult.PASS;
            TerminalInteractionEvents.openPinnedTerminal(serverPlayer, this);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Facing", this.getDirection().get3DDataValue());
        tag.putInt("PinYaw", this.getPinYaw());
        ItemStack stack = this.getPinnedStack();
        if (!stack.isEmpty()) tag.put("Item", stack.save(new CompoundTag()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Facing")) {
            this.setDirection(Direction.from3DDataValue(tag.getInt("Facing")));
        }
        if (tag.contains("PinYaw")) {
            this.setPinYaw(tag.getInt("PinYaw"));
        }
        if (tag.contains("Item", Tag.TAG_COMPOUND)) {
            this.setPinnedStack(ItemStack.of(tag.getCompound("Item")));
        }
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.getDirection().get3DDataValue());
        buffer.writeVarInt(this.getPinYaw());
        buffer.writeNbt(this.getPinnedStack().save(new CompoundTag()));
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buffer) {
        this.setDirection(Direction.from3DDataValue(buffer.readVarInt()));
        this.setPinYaw(buffer.readVarInt());
        CompoundTag tag = buffer.readNbt();
        if (tag != null) this.setPinnedStack(ItemStack.of(tag));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void dropItem(@Nullable Entity entity) {
        if (this.dropped || this.level().isClientSide) return;
        this.dropped = true;
        ItemStack stack = this.getPinnedStack().copy();
        if (!stack.isEmpty()) this.spawnAtLocation(stack, 0.5F);
    }

    /** Explicit unpin used by the packet and by the block-break hook. */
    public void unpinAndDrop() {
        if (this.isRemoved()) return;
        this.dropItem(null);
        this.discard();
    }

    @Override
    public void playPlacementSound() {
        this.playSound(SoundEvents.ITEM_FRAME_PLACE, 1.0F, 1.0F);
    }

    // 1.20.1 keeps the bounding-box math in recalculateBoundingBox() (like vanilla ItemFrame
    // in this version): centre = attachment pos centre - direction * 0.46875.
    @Override
    protected void recalculateBoundingBox() {
        if (this.direction != null) {
            double cx = (double) this.pos.getX() + 0.5D - (double) this.direction.getStepX() * 0.46875D;
            double cy = (double) this.pos.getY() + 0.5D - (double) this.direction.getStepY() * 0.46875D;
            double cz = (double) this.pos.getZ() + 0.5D - (double) this.direction.getStepZ() * 0.46875D;
            this.setPosRaw(cx, cy, cz);
            this.setBoundingBox(new AABB(cx - 0.2125D, cy - 0.2125D, cz - 0.2125D,
                    cx + 0.2125D, cy + 0.2125D, cz + 0.2125D));
        }
    }

    @Override
    public int getWidth() {
        return 8;
    }

    @Override
    public int getHeight() {
        return 8;
    }
}
