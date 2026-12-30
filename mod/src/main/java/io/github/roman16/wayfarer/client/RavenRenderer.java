package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.Raven;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class RavenRenderer extends MobRenderer<Raven, RavenRenderer.Shape> {
    private static final float SHADOW = 0.25f;

    RavenRenderer(EntityRendererProvider.Context context) {
        super(context, new Shape(Shape.mesh().bakeRoot()), SHADOW);
    }

    static final class Shape extends EntityModel<Raven> {
        private final ModelPart body;
        private final ModelPart head;
        private final ModelPart leftLeg;
        private final ModelPart leftWing;
        private final ModelPart rightLeg;
        private final ModelPart rightWing;
        private final ModelPart root;
        private float flap;

        Shape(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = root.getChild("head");
            leftLeg = root.getChild("left_leg");
            leftWing = body.getChild("left_wing");
            rightLeg = root.getChild("right_leg");
            rightWing = body.getChild("right_wing");
        }

        static LayerDefinition mesh() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -2, -4, 4, 4, 8), PartPose.offsetAndRotation(0, 19, 0, -0.45f, 0, 0));
            body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 12).addBox(-1.5f, -0.5f, 0, 3, 1, 6), PartPose.offsetAndRotation(0, -0.5f, 3.5f, 0.15f, 0, 0));
            body.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(24, 0).addBox(0, -0.5f, -3, 1, 4, 9), PartPose.offset(2, -1.5f, -0.5f));
            body.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(24, 0).mirror().addBox(-1, -0.5f, -3, 1, 4, 9), PartPose.offset(-2, -1.5f, -0.5f));
            PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 19).addBox(-1.5f, -2.5f, -2, 3, 3, 4), PartPose.offset(0, 16.2f, -3.2f));
            head.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(14, 19).addBox(-0.5f, -1.5f, -5, 1, 2, 3), PartPose.ZERO);
            root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(24, 13).addBox(-0.5f, 0, -1, 1, 3, 2), PartPose.offset(1, 21, 0.5f));
            root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(24, 13).addBox(-0.5f, 0, -1, 1, 3, 2), PartPose.offset(-1, 21, 0.5f));
            return LayerDefinition.create(mesh, 48, 32);
        }

        @Override
        public void prepareMobModel(Raven raven, float swing, float swung, float partial) {
            flap = Mth.lerp(partial, raven.flapBefore, raven.flap);
        }

        @Override
        public void setupAnim(Raven raven, float swing, float swung, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            head.xRot = pitch * Mth.DEG_TO_RAD;
            head.yRot = yaw * Mth.DEG_TO_RAD;
            if (raven.isFlying()) {
                float beat = Mth.cos(flap) * 0.9f;
                body.xRot = -0.05f;
                leftWing.zRot = -1.35f - beat;
                rightWing.zRot = 1.35f + beat;
                leftLeg.xRot = 1.1f;
                rightLeg.xRot = 1.1f;
                root.y = Mth.cos(flap) * 0.8f;
            } else {
                head.zRot = Mth.sin(age * 0.05f) > 0.86f ? 0.35f : 0;
                leftLeg.xRot = Mth.cos(swing) * swung;
                rightLeg.xRot = -Mth.cos(swing) * swung;
                root.y = 0;
            }
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int colour) {
            root.render(pose, buffer, light, overlay, colour);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Raven raven) {
        return Wayfarer.id("textures/entity/raven.png");
    }
}
