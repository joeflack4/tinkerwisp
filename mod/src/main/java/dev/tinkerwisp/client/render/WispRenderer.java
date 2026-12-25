package dev.tinkerwisp.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tinkerwisp.common.entity.WispEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class WispRenderer extends EntityRenderer<WispEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("tinkerwisp", "textures/entity/wisp.png");

    private final WispModel model;

    public WispRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new WispModel(context.bakeLayer(WispModel.LAYER));
    }

    @Override
    public void render(WispEntity wisp, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        float age = wisp.tickCount + partialTick;
        pose.pushPose();
        // A gentle bob.
        pose.translate(0, 0.25 + Math.sin(age * 0.12) * 0.08, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partialTick, wisp.yRotO, wisp.getYRot())));
        // Models are drawn upside down and mirrored.
        pose.scale(-1, -1, 1);
        model.setupAnim(wisp, 0, 0, age, 0, 0);
        // It gives its own light.
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(TEXTURE)), LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
        super.render(wisp, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(WispEntity wisp) {
        return TEXTURE;
    }
}
