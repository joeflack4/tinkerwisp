package dev.tinkerwisp.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tinkerwisp.common.entity.WispEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** A round body, two little wings, a tail and a faint glow around it. */
public final class WispModel extends EntityModel<WispEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("tinkerwisp", "wisp"), "main");

    private final ModelPart body;
    private final ModelPart leftWing;
    private final ModelPart rightWing;
    private final ModelPart tail;
    private final ModelPart glow;

    public WispModel(ModelPart root) {
        super(net.minecraft.client.renderer.RenderType::entityTranslucent);
        body = root.getChild("body");
        leftWing = root.getChild("left_wing");
        rightWing = root.getChild("right_wing");
        tail = root.getChild("tail");
        glow = root.getChild("glow");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4, -4, -4, 8, 8, 8), PartPose.ZERO);
        root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(40, 0)
                .addBox(0, -3, 0, 5, 4, 1), PartPose.offset(4, -1, 1));
        root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(40, 0).mirror()
                .addBox(-5, -3, 0, 5, 4, 1), PartPose.offset(-4, -1, 1));
        root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(40, 8)
                .addBox(-1, -1, 0, 2, 2, 3), PartPose.offsetAndRotation(0, 2, 4, -0.4f, 0, 0));
        root.addOrReplaceChild("glow", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-5, -5, -5, 10, 10, 10), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(WispEntity wisp, float limbSwing, float limbSwingAmount, float age, float headYaw,
                          float headPitch) {
        float flap = (float) Math.sin(age * 0.6f) * 0.5f;
        leftWing.yRot = -0.4f - flap;
        rightWing.yRot = 0.4f + flap;
        tail.yRot = (float) Math.sin(age * 0.15f) * 0.3f;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int colour) {
        // The see-through glow goes last, so that it does not hide the rest.
        for (ModelPart part : new ModelPart[] {body, leftWing, rightWing, tail, glow}) {
            part.render(pose, buffer, light, overlay, colour);
        }
    }
}
