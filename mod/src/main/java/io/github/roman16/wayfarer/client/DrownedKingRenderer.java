package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.DrownedKing;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

final class DrownedKingRenderer extends HumanoidMobRenderer<DrownedKing, DrownedKingRenderer.Shape> {
    private static final ResourceLocation SKIN = Wayfarer.id("textures/entity/drowned_king.png");
    private static final double CHEST = 0.62;
    private static final double HAND_ASIDE = 0.5;
    private static final double HAND_UP = 1.35;
    private static final float KNEELS = 0.5f;
    private static final float SCALE = 1.18f;
    private static final float SHADOW = 0.7f;
    private static final int CHAIN_LIGHT = 13;
    private static final int GLOWS = 7;

    DrownedKingRenderer(EntityRendererProvider.Context context) {
        super(context, new Shape(Shape.layer().bakeRoot()), SHADOW);
    }

    @Override
    public ResourceLocation getTextureLocation(DrownedKing king) {
        return SKIN;
    }

    @Override
    protected int getBlockLightLevel(DrownedKing king, BlockPos at) {
        return Math.max(super.getBlockLightLevel(king, at), GLOWS);
    }

    @Override
    protected void scale(DrownedKing king, PoseStack pose, float partial) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected void setupRotations(DrownedKing king, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(king, pose, bob, yaw, partial, scale);
        if (king.stance() == DrownedKing.Stance.STRANDED) {
            float down = Mth.clamp(king.stanceTicks(partial) / 8, 0, 1);
            pose.translate(0, -KNEELS * down, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-14 * down));
        }
    }

    @Override
    public boolean shouldRender(DrownedKing king, Frustum frustum, double x, double y, double z) {
        return king.held().isPresent() || super.shouldRender(king, frustum, x, y, z);
    }

    @Override
    public void render(DrownedKing king, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(king, yaw, partial, pose, buffers, light);
        king.held().ifPresent(held -> chain(king, held, partial, pose, buffers, light));
    }

    private static void chain(DrownedKing king, Entity held, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float yaw = Mth.rotLerp(partial, king.yBodyRotO, king.yBodyRot);
        Vec3 hand = Vec3.directionFromRotation(0, yaw).scale(HAND_ASIDE).add(Vec3.directionFromRotation(0, yaw + 90).scale(HAND_ASIDE)).add(0, HAND_UP, 0);
        Vec3 chest = held.getPosition(partial).add(0, held.getBbHeight() * CHEST, 0).subtract(king.getPosition(partial));
        Chains.draw(pose, buffers, Chains.LINKS, hand, chest, LightTexture.pack(CHAIN_LIGHT, LightTexture.sky(light)));
    }

    static final class Shape extends PlayerModel<DrownedKing> {
        Shape(ModelPart root) {
            super(root, false);
        }

        static LayerDefinition layer() {
            MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
            CubeListBuilder crown = CubeListBuilder.create();
            crown.texOffs(0, 64).addBox(-4.5f, -10, -4.5f, 9, 3, 9);
            for (int[] spike : new int[][] {{-5, -5}, {-1, -5}, {3, -5}, {-5, 3}, {3, 3}, {-1, 3}}) {
                crown.texOffs(36, 64).addBox(spike[0] + 0.5f, -12, spike[1] + 0.5f, 1, 2, 1);
            }
            mesh.getRoot().getChild("head").addOrReplaceChild("crown", crown, PartPose.rotation(-0.08f, 0, 0.09f));
            mesh.getRoot().getChild("body").addOrReplaceChild("chains", CubeListBuilder.create().texOffs(0, 76).addBox(-4.6f, 0, -2.6f, 9.2f, 12, 5.2f), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 96);
        }

        @Override
        public void setupAnim(DrownedKing king, float swing, float swung, float age, float yaw, float pitch) {
            rightArmPose = HumanoidModel.ArmPose.EMPTY;
            super.setupAnim(king, swing, swung, age, yaw, pitch);
            float ticks = king.stanceTicks(age - king.tickCount);
            float sway = Mth.sin(age * 0.07f) * 0.05f;
            switch (king.stance()) {
                case THROWS -> {
                    float up = Mth.clamp(ticks / 12, 0, 1);
                    rightArm.setRotation(-2.7f * up, 0.2f, 0.25f * up);
                    leftArm.setRotation(-1.2f * up, 0.3f, 0);
                }
                case MISSED -> {
                    rightArm.setRotation(Mth.lerp(Mth.clamp(ticks / 5, 0, 1), -2.7f, -0.9f), 0, 0);
                    leftArm.setRotation(-0.3f, 0, -0.1f);
                }
                case TUGS -> {
                    float heave = Mth.sin(age * 0.5f) * 0.25f;
                    rightArm.setRotation(-1.35f + heave, -0.25f, 0);
                    leftArm.setRotation(-1.2f - heave, 0.45f, 0);
                    body.xRot = -0.12f;
                }
                case STRIKES -> {
                    float up = Mth.clamp(ticks / 9, 0, 1);
                    rightArm.setRotation(-3 * up, 0, 0.1f);
                    leftArm.setRotation(-3 * up, 0, -0.1f);
                }
                case STRUCK -> {
                    float down = Mth.clamp(ticks / 4, 0, 1);
                    rightArm.setRotation(Mth.lerp(down, -3, -0.5f), 0, 0);
                    leftArm.setRotation(Mth.lerp(down, -3, -0.5f), 0, 0);
                }
                case STRANDED -> {
                    head.xRot = 0.75f + sway;
                    rightArm.setRotation(-0.75f + sway, 0, 0.2f);
                    leftArm.setRotation(-0.75f - sway, 0, -0.2f);
                    rightLeg.xRot = 1.35f;
                    leftLeg.xRot = 1.1f;
                }
                case WAITS -> {
                    rightArm.xRot += sway;
                    leftArm.xRot -= sway;
                }
            }
            hat.copyFrom(head);
            jacket.copyFrom(body);
            leftPants.copyFrom(leftLeg);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            rightSleeve.copyFrom(rightArm);
        }
    }
}
