package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.Sister;
import io.github.roman16.wayfarer.walk.Sister.Role;
import io.github.roman16.wayfarer.walk.Sister.Stance;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class SisterRenderer extends HumanoidMobRenderer<Sister, SisterRenderer.Poses> {
    private static final ResourceLocation ELDER = Wayfarer.id("textures/entity/elder_sister.png");
    private static final ResourceLocation YOUNGER = Wayfarer.id("textures/entity/younger_sister.png");
    private static final double SEAT = 0.6;
    private static final float SHADOW = 0.5f;

    SisterRenderer(EntityRendererProvider.Context context) {
        super(context, new Poses(context), SHADOW);
    }

    @Override
    public ResourceLocation getTextureLocation(Sister sister) {
        return sister.role() == Role.SHIELD ? ELDER : YOUNGER;
    }

    @Override
    protected void setupRotations(Sister sister, PoseStack pose, float bob, float yaw, float partial, float scale) {
        if (sister.beaten()) {
            pose.translate(0, -SEAT, 0);
        }
        super.setupRotations(sister, pose, bob, yaw, partial, scale);
        pose.mulPose(Axis.XP.rotationDegrees(-lean(sister, partial)));
    }

    private static float into(Sister sister, float partial) {
        int ticks = sister.stance().ticks();
        return ticks == 0 ? 1 : (float) Mth.smoothstep(Mth.clamp(sister.stanceTicks(partial) / ticks, 0, 1));
    }

    private static float lean(Sister sister, float partial) {
        float into = into(sister, partial);
        boolean shield = sister.role() == Role.SHIELD;
        return switch (sister.stance()) {
            case WINDS -> (shield ? -8 : 16) * into;
            case DASHES -> 28;
            case BASHES -> 20;
            case OPEN -> (shield ? 18 : 24) * (1 - into * into);
            case STANDS, GUARDS, BEATEN -> 0;
        };
    }

    static final class Poses extends PlayerModel<Sister> {
        Poses(EntityRendererProvider.Context context) {
            super(context.bakeLayer(ModelLayers.PLAYER), false);
        }

        @Override
        public void setupAnim(Sister sister, float swing, float swung, float age, float yaw, float pitch) {
            riding = sister.beaten();
            super.setupAnim(sister, swing, swung, age, yaw, pitch);
            float partial = age - sister.tickCount;
            float into = into(sister, partial);
            if (sister.beaten()) {
                head.xRot = 0.35f;
                leftArm.setRotation(-0.7f, 0.3f, 0);
                rightArm.setRotation(-0.7f, -0.3f, 0);
            } else if (sister.fights() || sister.stance() != Stance.STANDS) {
                if (sister.role() == Role.SHIELD) {
                    shield(sister.stance(), into);
                } else {
                    blades(sister.stance(), into, age);
                }
            }
            hat.copyFrom(head);
            jacket.copyFrom(body);
            leftPants.copyFrom(leftLeg);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            rightSleeve.copyFrom(rightArm);
        }

        private void shield(Stance stance, float into) {
            switch (stance) {
                case WINDS -> leftArm.setRotation(Mth.lerp(into, -1.05f, -0.3f), Mth.lerp(into, 0.75f, -0.5f), 0);
                case BASHES -> leftArm.setRotation(-1.5f, 0.35f, 0);
                case OPEN -> leftArm.setRotation(Mth.lerp(into, -0.2f, -1.05f), Mth.lerp(into, 0, 0.75f), 0);
                default -> leftArm.setRotation(-1.05f, 0.75f, 0);
            }
            rightArm.setRotation(-0.45f, -0.2f, 0.15f);
        }

        private void blades(Stance stance, float into, float age) {
            switch (stance) {
                case WINDS -> {
                    leftArm.setRotation(Mth.lerp(into, -0.5f, 0.9f), 0.2f, -0.35f * into);
                    rightArm.setRotation(Mth.lerp(into, -0.5f, 0.9f), -0.2f, 0.35f * into);
                }
                case DASHES -> {
                    leftArm.setRotation(-1.7f + Mth.sin(age * 1.6f) * 0.9f, 0.3f, 0);
                    rightArm.setRotation(-1.7f - Mth.sin(age * 1.6f) * 0.9f, -0.3f, 0);
                }
                case OPEN -> {
                    leftArm.setRotation(Mth.lerp(into, -0.1f, -0.5f), 0, -0.1f);
                    rightArm.setRotation(Mth.lerp(into, -0.1f, -0.5f), 0, 0.1f);
                    head.xRot = Mth.lerp(into, 0.5f, head.xRot);
                }
                default -> {
                    leftArm.setRotation(-0.7f + Mth.sin(age * 0.12f) * 0.05f, 0.35f, 0);
                    rightArm.setRotation(-0.7f - Mth.sin(age * 0.12f) * 0.05f, -0.35f, 0);
                }
            }
        }
    }
}
