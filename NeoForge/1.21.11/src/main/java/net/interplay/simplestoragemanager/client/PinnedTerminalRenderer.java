package net.interplay.simplestoragemanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;

public final class PinnedTerminalRenderer extends EntityRenderer<PinnedTerminalEntity, ItemFrameRenderState> {
    private final ItemModelResolver itemModelResolver;

    public PinnedTerminalRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
        this.shadowRadius = 0.0F;
    }

    @Override public ItemFrameRenderState createRenderState() { return new PinState(); }

    static final class PinState extends ItemFrameRenderState {
        float pinYaw;
    }

    @Override
    public void extractRenderState(PinnedTerminalEntity entity, ItemFrameRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.direction = entity.getDirection();
        if (state instanceof PinState pinState) pinState.pinYaw = entity.getPinYaw();
        itemModelResolver.updateForTopItem(state.item, entity.getPinnedStack(), ItemDisplayContext.FIXED,
                entity.level(), entity, entity.getId());
    }

    @Override
    public void submit(ItemFrameRenderState state, PoseStack pose, SubmitNodeCollector collector,
                       net.minecraft.client.renderer.state.CameraRenderState camera) {
        if (!state.item.isEmpty()) {
            pose.pushPose();
            Direction direction = state.direction;
            // Pose copied from vanilla ItemFrameRenderer.submit (calibrated for the entity
            // origin, the FIXED display transform's rotation, and the item renderer's own
            // -0.5 centering — do NOT add another centering translate here).
            pose.translate(-direction.getStepX() * 0.3, 0.25, -direction.getStepZ() * 0.3);
            pose.translate(direction.getStepX() * 0.46875, direction.getStepY() * 0.46875,
                    direction.getStepZ() * 0.46875);
            // Correction on top of the entity centre: the pipeline above leaves the visual
            // centre at centre - step*0.26875 + 0.25Y (walls), centre + 0.28125Y (floor) or
            // centre + 0.21875Y (ceiling). Adding the inverse puts it back on the centre.
            if (direction.getAxis().isHorizontal()) {
                pose.translate(direction.getStepX() * 0.26875, -0.25, direction.getStepZ() * 0.26875);
            } else if (direction == Direction.UP) {
                pose.translate(0.0, -0.28125, 0.0);
            } else {
                pose.translate(0.0, -0.21875, 0.0);
            }
            float xRot;
            float yRot;
            if (direction.getAxis().isHorizontal()) {
                xRot = 0.0F;
                yRot = 180.0F - direction.toYRot();
            } else {
                // Outermost world yaw for floor/ceiling (applied first so it wraps the tilt).
                float pinYaw = state instanceof PinState pinState ? pinState.pinYaw : 0.0F;
                pose.mulPose(Axis.YP.rotationDegrees(pinYaw));
                xRot = -90.0F * direction.getAxisDirection().getStep();
                yRot = 180.0F;
            }
            pose.mulPose(Axis.XP.rotationDegrees(xRot));
            pose.mulPose(Axis.YP.rotationDegrees(yRot));
            pose.translate(0.0F, 0.0F, 0.4375F);
            pose.scale(0.85F, 0.85F, 0.85F);
            state.item.submit(pose, collector, 0x00F000F0, 0, 0);
            pose.popPose();
        }
        super.submit(state, pose, collector, camera);
    }
}
