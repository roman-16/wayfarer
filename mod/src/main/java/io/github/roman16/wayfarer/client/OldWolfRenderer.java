package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.OldWolf;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class OldWolfRenderer extends MobRenderer<OldWolf, OldWolfRenderer.Shape> {
    private static final float BIG = 1.55f;
    private static final float SHADOW = 0.8f;

    OldWolfRenderer(EntityRendererProvider.Context context) {
        super(context, new Shape(LayerDefinition.create(WolfModel.createMeshDefinition(CubeDeformation.NONE), 64, 32).bakeRoot()), SHADOW);
    }

    static final class Shape extends EntityModel<OldWolf> {
        private final ModelPart head;
        private final ModelPart leftFront;
        private final ModelPart leftHind;
        private final ModelPart mane;
        private final ModelPart rightFront;
        private final ModelPart rightHind;
        private final ModelPart root;
        private final ModelPart tail;

        Shape(ModelPart root) {
            this.root = root;
            head = root.getChild("head");
            leftFront = root.getChild("left_front_leg");
            leftHind = root.getChild("left_hind_leg");
            mane = root.getChild("upper_body");
            rightFront = root.getChild("right_front_leg");
            rightHind = root.getChild("right_hind_leg");
            tail = root.getChild("tail");
        }

        @Override
        public void setupAnim(OldWolf wolf, float swing, float swung, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            boolean growls = wolf.growls();
            head.xRot = pitch * Mth.DEG_TO_RAD + (growls ? 0.12f : 0.2f);
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.y += growls ? 3.2f : 1.6f;
            mane.y += growls ? 0.8f : 0.3f;
            rightHind.xRot = Mth.cos(swing * 0.6662f) * 1.4f * swung;
            leftHind.xRot = Mth.cos(swing * 0.6662f + Mth.PI) * 1.4f * swung;
            rightFront.xRot = Mth.cos(swing * 0.6662f + Mth.PI) * 1.4f * swung;
            leftFront.xRot = Mth.cos(swing * 0.6662f) * 1.4f * swung;
            tail.xRot = growls ? 1.7f : 0.75f + Mth.cos(age * 0.06f) * 0.05f;
            tail.yRot = Mth.cos(swing * 0.6662f) * 0.6f * swung;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int colour) {
            root.render(pose, buffer, light, overlay, colour);
        }
    }

    @Override
    protected void scale(OldWolf wolf, PoseStack pose, float partial) {
        pose.scale(BIG, BIG, BIG);
    }

    @Override
    public ResourceLocation getTextureLocation(OldWolf wolf) {
        return Wayfarer.id("textures/entity/old_wolf.png");
    }
}
