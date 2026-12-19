package net.interplay.simplestoragemanager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.interplay.simplestoragemanager.entity.PinnedTerminalEntity;

public final class PinnedTerminalRenderer extends EntityRenderer<PinnedTerminalEntity> {
    public PinnedTerminalRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(PinnedTerminalEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        ItemStack stack = entity.getPinnedStack();
        if (!stack.isEmpty()) {
            pose.pushPose();
            // Pose copied from vanilla ItemFrameRenderer (calibrated for the entity origin,
            // the FIXED display transform's rotation, and ItemRenderer's internal -0.5
            // centering — do NOT add another centering translate here).
            Direction direction = entity.getDirection();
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

    @Override
    public ResourceLocation getTextureLocation(PinnedTerminalEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
