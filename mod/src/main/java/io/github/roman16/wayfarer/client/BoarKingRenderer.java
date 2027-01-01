package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.BoarKing;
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

final class BoarKingRenderer extends MobRenderer<BoarKing, BoarKingRenderer.Shape> {
    private static final ResourceLocation SKIN = Wayfarer.id("textures/entity/boar_king.png");
    private static final float SHADOW = 1.3f;

    BoarKingRenderer(EntityRendererProvider.Context context) {
        super(context, new Shape(Shape.layer().bakeRoot()), SHADOW);
    }

    @Override
    public ResourceLocation getTextureLocation(BoarKing boar) {
        return SKIN;
    }

    static final class Shape extends EntityModel<BoarKing> {
        private static final int WIDE = 256;
        private static final int TALL = 128;
        private final ModelPart body;
        private final ModelPart head;
        private final ModelPart leftEar;
        private final ModelPart leftFront;
        private final ModelPart leftHind;
        private final ModelPart rightEar;
        private final ModelPart rightFront;
        private final ModelPart rightHind;
        private final ModelPart root;
        private final ModelPart tail;

        Shape(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            leftEar = head.getChild("left_ear");
            leftFront = root.getChild("left_front");
            leftHind = root.getChild("left_hind");
            rightEar = head.getChild("right_ear");
            rightFront = root.getChild("right_front");
            rightHind = root.getChild("right_hind");
            tail = body.getChild("tail");
        }

        static LayerDefinition layer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-13, -25, -18, 26, 26, 22).texOffs(0, 48).addBox(-10, -20, 4, 20, 20, 20), PartPose.offset(0, 11, 0));
            body.addOrReplaceChild("mane", CubeListBuilder.create().texOffs(96, 0).addBox(-2, -32, -17, 4, 8, 20), PartPose.offset(0, 0, 0));
            body.addOrReplaceChild("back_mane", CubeListBuilder.create().texOffs(144, 0).addBox(-1.5f, -24, 2, 3, 5, 18), PartPose.offset(0, 0, 0));
            PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(96, 28).addBox(-9, -8, -16, 18, 17, 16).texOffs(164, 28).addBox(-6, -1, -27, 12, 10, 11).texOffs(210, 28).addBox(-7, -3, -28, 14, 3, 2), PartPose.offset(0, -10, -17));
            head.addOrReplaceChild("left_ear", CubeListBuilder.create().texOffs(0, 24).addBox(0, -6, -1, 6, 7, 2), PartPose.offsetAndRotation(7, -7, -6, 0, 0.2f, 0.7f));
            head.addOrReplaceChild("right_ear", CubeListBuilder.create().texOffs(0, 24).mirror().addBox(-6, -6, -1, 6, 7, 2), PartPose.offsetAndRotation(-7, -7, -6, 0, -0.2f, -0.7f));
            for (int side : new int[] {-1, 1}) {
                PartDefinition tusk = head.addOrReplaceChild(side < 0 ? "right_tusk" : "left_tusk", CubeListBuilder.create().texOffs(80, 48).addBox(-1.5f, -1.5f, -7, 3, 3, 8), PartPose.offsetAndRotation(side * 7, 6, -20, 0, -side * 0.45f, 0));
                tusk.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(80, 60).addBox(-1, -8, -1, 2, 8, 2), PartPose.offsetAndRotation(0, 0, -6, 0.35f, 0, side * 0.15f));
            }
            leg(root, "left_front", 8, -11, 0);
            leg(root, "right_front", -8, -11, 0);
            leg(root, "left_hind", 6, 18, 36);
            leg(root, "right_hind", -6, 18, 36);
            body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(80, 72).addBox(-1, 0, 0, 2, 10, 2), PartPose.offsetAndRotation(0, -18, 24, 0.3f, 0, 0));
            body.addOrReplaceChild("lance", CubeListBuilder.create().texOffs(248, 64).addBox(-1, -34, -1, 2, 36, 2).texOffs(232, 64).addBox(-2, -4, -2, 4, 2, 4), PartPose.offsetAndRotation(5, -22, 6, -0.75f, 0, 0.45f));
            return LayerDefinition.create(mesh, WIDE, TALL);
        }

        private static void leg(PartDefinition root, String name, float x, float z, int across) {
            root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(96 + across, 64).addBox(-4.5f, 0, -4.5f, 9, 10, 9).texOffs(96 + across, 84).addBox(-3, 10, -3.5f, 6, 3, 7), PartPose.offset(x, 11, z));
        }

        @Override
        public void setupAnim(BoarKing boar, float swing, float swung, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            BoarKing.Stance stance = boar.stance();
            float ticks = boar.stanceTicks(age - boar.tickCount);
            boolean gallops = stance == BoarKing.Stance.CHARGES;
            float pace = gallops ? age * 0.9f : swing * 0.6f;
            float wide = gallops ? 1.1f : Math.min(1, swung * 1.6f) * 0.8f;
            rightFront.xRot = Mth.cos(pace) * wide;
            leftFront.xRot = Mth.cos(pace + (gallops ? 0.6f : Mth.PI)) * wide;
            rightHind.xRot = Mth.cos(pace + Mth.PI) * wide;
            leftHind.xRot = Mth.cos(pace + (gallops ? Mth.PI + 0.6f : 0)) * wide;
            body.y += Mth.sin(age * 0.08f) * 0.25f + (gallops ? Mth.abs(Mth.sin(pace)) * -2 : 0);
            tail.zRot = Mth.sin(age * (gallops ? 0.8f : 0.15f)) * 0.4f;
            leftEar.zRot += Mth.sin(age * 0.11f) * 0.08f;
            rightEar.zRot -= Mth.sin(age * 0.13f) * 0.08f;
            switch (stance) {
                case DIGS -> {
                    head.xRot = 0.55f + Mth.sin(age * 0.35f) * 0.12f;
                    head.yRot = Mth.sin(age * 0.07f) * 0.25f;
                }
                case PAWS -> {
                    head.xRot = 0.35f;
                    body.xRot = 0.08f;
                    rightFront.xRot = -0.3f + Mth.sin(ticks * 0.78f) * 0.7f;
                }
                case CHARGES -> head.xRot = 0.45f + Mth.sin(pace) * 0.06f;
                case SKIDS -> {
                    body.xRot = -0.1f * Math.max(0, 1 - ticks / 12);
                    head.xRot = -0.1f;
                    rightFront.xRot = -0.7f * Math.max(0, 1 - ticks / 14);
                    leftFront.xRot = rightFront.xRot;
                }
                case STUCK -> {
                    float tugs = Mth.sin(ticks * 1.1f) * (Mth.sin(ticks * 0.16f) > 0 ? 1 : 0.2f);
                    head.xRot = 0.5f;
                    body.xRot = 0.1f + tugs * 0.03f;
                    body.zRot = tugs * 0.06f;
                    rightFront.xRot = -0.5f;
                    leftFront.xRot = -0.4f;
                    rightHind.xRot = tugs * 0.3f;
                    leftHind.xRot = -tugs * 0.3f;
                }
                case TOSSES -> head.xRot = ticks < 7 ? 0.6f * ticks / 7 : Mth.lerp(Math.min(1, (ticks - 7) / 4), 0.6f, -0.7f);
            }
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int colour) {
            root.render(pose, buffer, light, overlay, colour);
        }
    }
}
