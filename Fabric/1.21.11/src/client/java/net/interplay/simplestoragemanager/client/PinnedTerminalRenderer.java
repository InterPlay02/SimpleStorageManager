package net.interplay.simplestoragemanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;

public final class PinnedTerminalRenderer extends EntityRenderer<PinnedTerminalEntity, PinnedTerminalRenderer.State> {
    private final ItemModelResolver itemModelResolver;

    public PinnedTerminalRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(PinnedTerminalEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.stack = entity.getPinnedStack().copy();
        this.itemModelResolver.updateForNonLiving(state.item, state.stack, ItemDisplayContext.FIXED, entity);
        state.direction = entity.getDirection();
        state.pinYaw = entity.getPinYaw();
        state.xRot = entity.getXRot();
        state.yRot = entity.getYRot();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collectors, CameraRenderState cameraState) {
        super.submit(state, pose, collectors, cameraState);
        if (state.item.isEmpty()) return;
        pose.pushPose();
        Direction direction = state.direction;
        // Pose copied from vanilla ItemFrameRenderer (calibrated for the entity origin,
        // the FIXED display transform's rotation, and ItemRenderer's internal -0.5
        // centering — do NOT add another centering translate here).
        pose.translate(-direction.getStepX() * 0.3, 0.25, -direction.getStepZ() * 0.3);
        pose.translate(direction.getStepX() * 0.46875, direction.getStepY() * 0.46875,
                direction.getStepZ() * 0.46875);
        if (direction.getAxis().isHorizontal()) {
            pose.translate(direction.getStepX() * 0.26875, -0.25, direction.getStepZ() * 0.26875);
        } else if (direction == Direction.UP) {
            pose.translate(0.0, -0.28125, 0.0);
        } else {
            pose.translate(0.0, -0.21875, 0.0);
        }
        if (!direction.getAxis().isHorizontal()) {
            pose.mulPose(Axis.YP.rotationDegrees(state.pinYaw));
        }
        pose.mulPose(Axis.XP.rotationDegrees(state.xRot));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - state.yRot));
        pose.translate(0.0F, 0.0F, 0.4375F);
        pose.scale(0.85F, 0.85F, 0.85F);
        state.item.submit(pose, collectors, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }

    static final class State extends EntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        ItemStack stack = ItemStack.EMPTY;
        Direction direction = Direction.NORTH;
        float pinYaw;
        float xRot;
        float yRot;
    }
}
