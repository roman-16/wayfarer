package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Knight;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

final class KnightRenderer extends HumanoidMobRenderer<Knight, KnightRenderer.Stances> {
    private static final ResourceLocation SKIN = Wayfarer.id("textures/entity/knight.png");
    private static final float SCALE = 1.08f;
    private static final float SHADOW = 0.6f;

    KnightRenderer(EntityRendererProvider.Context context) {
        super(context, new Stances(context), SHADOW);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    protected void scale(Knight knight, PoseStack pose, float partial) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected void setupRotations(Knight knight, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(knight, pose, bob, yaw, partial, scale);
        pose.mulPose(Axis.XP.rotationDegrees(-Grip.of(knight, partial).lean()));
    }

    @Override
    public ResourceLocation getTextureLocation(Knight knight) {
        return SKIN;
    }

    private record Grip(float armYaw, float armPitch, float bladeYaw, float bladePitch, float reach, float lean, float turn) {
        private static final Grip REST = new Grip(-8, -40, -4, 55, 0, 0, 0);
        private static final Grip SIDE = new Grip(75, -15, 160, 12, 0, 0, 35);
        private static final Grip ACROSS = new Grip(-60, -25, -140, 5, 1, 6, -35);
        private static final Grip ABOVE = new Grip(0, 58, 0, 148, 0, -8, 0);
        private static final Grip GROUND = new Grip(0, -68, 0, 20, 3, 24, 0);
        private static final Grip DRAWN = new Grip(4, -112, 0, 0, -5, -4, 25);
        private static final Grip OUT = new Grip(0, -72, 0, 8, 5, 16, -10);
        private static final Grip DROPPED = new Grip(35, -88, 40, 0, 0, -10, 0);
        private static final float BLOW_BEFORE = 3;
        private static final float BLOW_TICKS = 6;
        private static final float HELD_TICKS = 8;

        private static Grip raised(Grip aim, Knight.Stance stance, float ticks) {
            return REST.towards(aim, Mth.sin(Mth.clamp(ticks / (Knight.ticks(stance) - HELD_TICKS), 0, 1) * Mth.HALF_PI));
        }

        private static Grip winding(Grip aim, Grip end, Knight.Stance stance, float ticks) {
            return raised(aim, stance, ticks).towards(end, Mth.clamp((ticks - Knight.ticks(stance) + BLOW_BEFORE) / BLOW_TICKS, 0, 1));
        }

        private static Grip struck(Grip aim, Grip end, Knight.Stance stance, float ticks) {
            Grip blow = aim.towards(end, Mth.clamp((ticks + BLOW_BEFORE) / BLOW_TICKS, 0, 1));
            return blow.towards(REST, Mth.clamp((ticks - Knight.ticks(stance) + HELD_TICKS) / HELD_TICKS, 0, 1));
        }

        static Grip of(Knight knight, float partial) {
            Knight.Stance stance = knight.stance();
            float ticks = knight.stanceTicks(partial);
            return switch (stance) {
                case READY -> REST;
                case SWEEP -> winding(SIDE, ACROSS, stance, ticks);
                case SWEPT -> struck(SIDE, ACROSS, stance, ticks);
                case OVERHEAD -> winding(ABOVE, GROUND, stance, ticks);
                case STRUCK -> struck(ABOVE, GROUND, stance, ticks);
                case THRUST -> winding(DRAWN, OUT, stance, ticks);
                case THRUSTED -> struck(DRAWN, OUT, stance, ticks);
                case STAGGERED -> struck(OUT, DROPPED, stance, ticks);
            };
        }

        private Grip towards(Grip other, float part) {
            return new Grip(Mth.lerp(part, armYaw, other.armYaw), Mth.lerp(part, armPitch, other.armPitch), Mth.lerp(part, bladeYaw, other.bladeYaw),
                    Mth.lerp(part, bladePitch, other.bladePitch), Mth.lerp(part, reach, other.reach), Mth.lerp(part, lean, other.lean), Mth.lerp(part, turn, other.turn));
        }
    }

    static final class Stances extends PlayerModel<Knight> {
        private static final float ARM_LENGTH = 9;
        private static final float DOWN = 0.35f;
        private static final float STRIDE = 0.3f;

        Stances(EntityRendererProvider.Context context) {
            super(context.bakeLayer(ModelLayers.PLAYER), false);
        }

        private static Vector3f direction(float yaw, float pitch) {
            float turned = yaw * Mth.DEG_TO_RAD;
            float up = pitch * Mth.DEG_TO_RAD;
            return new Vector3f(-Mth.sin(turned) * Mth.cos(up), -Mth.sin(up), -Mth.cos(turned) * Mth.cos(up));
        }

        private static void aim(ModelPart arm, Vector3f along, Vector3f blade) {
            Vector3f back = new Vector3f(blade).sub(new Vector3f(along).mul(along.dot(blade))).normalize().negate();
            Vector3f side = new Vector3f(along).cross(back);
            Vector3f angles = new Matrix3f(side, along, back).getEulerAnglesZYX(new Vector3f());
            arm.setRotation(angles.x, angles.y, angles.z);
        }

        @Override
        public void setupAnim(Knight knight, float swing, float swung, float age, float yaw, float pitch) {
            super.setupAnim(knight, swing, swung, age, yaw, pitch);
            Grip grip = Grip.of(knight, age - knight.tickCount);
            float turn = grip.turn() * Mth.DEG_TO_RAD;
            body.yRot = turn;
            rightArm.x = -Mth.cos(turn) * 5;
            rightArm.z = Mth.sin(turn) * 5 - grip.reach();
            leftArm.x = Mth.cos(turn) * 5;
            leftArm.z = -Mth.sin(turn) * 5 - grip.reach();
            Vector3f along = direction(grip.armYaw(), grip.armPitch() + Mth.sin(age * 0.08f) * 2);
            Vector3f blade = direction(grip.bladeYaw(), grip.bladePitch());
            aim(rightArm, along, blade);
            Vector3f hand = new Vector3f(along).mul(ARM_LENGTH).add(rightArm.x, rightArm.y, rightArm.z);
            aim(leftArm, hand.sub(leftArm.x, leftArm.y, leftArm.z).normalize(), blade);
            if (knight.stance() != Knight.Stance.READY) {
                rightLeg.xRot = STRIDE;
                leftLeg.xRot = -STRIDE;
            }
            if (knight.stance() == Knight.Stance.STAGGERED) {
                head.xRot = DOWN + Mth.sin(age * 0.6f) * 0.08f;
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
