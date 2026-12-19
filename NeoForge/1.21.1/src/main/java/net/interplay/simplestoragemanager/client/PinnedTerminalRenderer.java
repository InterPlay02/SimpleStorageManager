package net.interplay.simplestoragemanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;

public final class PinnedTerminalRenderer extends EntityRenderer<PinnedTerminalEntity> {
    public PinnedTerminalRenderer(EntityRendererProvider.Context context) { super(context); shadowRadius = 0.0F; }

    @Override public void render(PinnedTerminalEntity entity, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int packedLight) {
        ItemStack stack = entity.getPinnedStack();
        if (!stack.isEmpty()) {
            pose.pushPose();
            // Pose copied from vanilla ItemFrameRenderer (which is calibrated for the entity
            // origin, the FIXED display transform's own rotation, and ItemRenderer's internal
            // -0.5 centering — do NOT add another centering translate here).
            Direction direction = entity.getDirection();
            net.minecraft.world.phys.Vec3 renderOffset = new net.minecraft.world.phys.Vec3(
                    (double) ((float) direction.getStepX() * 0.3F), -0.25, (double) ((float) direction.getStepZ() * 0.3F));
            pose.translate(-renderOffset.x(), -renderOffset.y(), -renderOffset.z());
            pose.translate((double) direction.getStepX() * 0.46875, (double) direction.getStepY() * 0.46875,
                    (double) direction.getStepZ() * 0.46875);
            // Correction on top of the logged entity centre: the vanilla pipeline above leaves
            // the visual centre at centre - step*0.26875 + 0.25Y (walls), centre + 0.28125Y
            // (floor) or centre + 0.21875Y (ceiling), i.e. inside the support block (or floating
            // over the floor). Adding the inverse puts the visual centre back on the logged
            // centre: 0.03125 outside the face, centred on it.
            if (direction.getAxis().isHorizontal()) {
                pose.translate(direction.getStepX() * 0.26875, -0.25, direction.getStepZ() * 0.26875);
            } else if (direction == Direction.UP) {
                pose.translate(0.0, -0.28125, 0.0);
            } else {
                pose.translate(0.0, -0.21875, 0.0);
            }
            if (!direction.getAxis().isHorizontal()) {
                // Outermost world yaw for floor/ceiling: item top follows the player's
                // horizontal facing at placement (vanilla lever behaviour). Applied first
                // so it wraps the vanilla tilt below.
                pose.mulPose(Axis.YP.rotationDegrees(entity.getPinYaw()));
            }
            pose.mulPose(Axis.XP.rotationDegrees(entity.getXRot()));
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - entity.getYRot()));
            pose.translate(0.0F, 0.0F, 0.4375F);
            pose.scale(0.85F, 0.85F, 0.85F);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
                    packedLight, OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId());
            pose.popPose();
        }
        super.render(entity, yaw, partialTick, pose, buffers, packedLight);
    }

    @Override public ResourceLocation getTextureLocation(PinnedTerminalEntity entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
