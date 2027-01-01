package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.jungle.Crowd;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Posture;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;

final class FolkRenderer<T extends PathfinderMob> extends HumanoidMobRenderer<T, PlayerModel<T>> {
    private static final double JUMPS = 0.35;
    private static final double LEAN = 0.25;
    private static final double SEAT = 0.6;
    private static final float DYING_LEAN = 18;
    private static final float SHADOW = 0.5f;

    private final Function<T, Posture> posture;
    private final Function<T, Float> size;
    private final Function<T, ResourceLocation> skin;

    FolkRenderer(EntityRendererProvider.Context context, Function<T, ResourceLocation> skin, Function<T, Posture> posture, Function<T, Float> size) {
        super(context, new Seated<>(context, posture), SHADOW);
        this.posture = posture;
        this.size = size;
        this.skin = skin;
    }

    private static boolean seated(Posture posture) {
        return posture != Posture.STANDING;
    }

    private static final class Seated<T extends PathfinderMob> extends PlayerModel<T> {
        private final Function<T, Posture> posture;

        Seated(EntityRendererProvider.Context context, Function<T, Posture> posture) {
            super(context.bakeLayer(ModelLayers.PLAYER), false);
            this.posture = posture;
        }

        @Override
        public void setupAnim(T entity, float swing, float swung, float age, float yaw, float pitch) {
            Posture now = posture.apply(entity);
            riding |= seated(now);
            super.setupAnim(entity, swing, swung, age, yaw, pitch);
            switch (now) {
                case DEAD -> slumped();
                case DYING -> failing(age);
                case NAPPING -> nodding(age);
                case SITTING, STANDING -> {}
            }
            if (entity instanceof Person person && person.who().masked()) {
                feels(person, age);
            }
            hat.copyFrom(head);
            leftPants.copyFrom(leftLeg);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            rightSleeve.copyFrom(rightArm);
        }

        private void feels(Person person, float age) {
            float strong = CrowdMood.strength();
            float beat = age * 0.5f + person.getId();
            switch (CrowdMood.mood()) {
                case CALM -> {}
                case CHEERS -> {
                    leftArm.xRot = Mth.lerp(strong, leftArm.xRot, -2.7f + Mth.sin(beat) * 0.35f);
                    rightArm.xRot = Mth.lerp(strong, rightArm.xRot, -2.7f + Mth.cos(beat) * 0.35f);
                }
                case LAUGHS -> {
                    head.xRot = Mth.lerp(strong, head.xRot, -0.45f + Mth.sin(beat * 2.4f) * 0.12f);
                    leftArm.setRotation(Mth.lerp(strong, leftArm.xRot, -0.8f), Mth.lerp(strong, leftArm.yRot, 0.7f), leftArm.zRot);
                    rightArm.setRotation(Mth.lerp(strong, rightArm.xRot, -0.8f), Mth.lerp(strong, rightArm.yRot, -0.7f), rightArm.zRot);
                }
                case SINGS -> {
                    head.zRot = strong * Mth.sin(age * 0.18f) * 0.3f;
                    leftArm.xRot = Mth.lerp(strong, leftArm.xRot, -2.9f);
                    rightArm.xRot = Mth.lerp(strong, rightArm.xRot, -2.9f);
                    leftArm.zRot = strong * Mth.sin(age * 0.18f) * 0.4f;
                    rightArm.zRot = strong * Mth.sin(age * 0.18f) * 0.4f;
                }
                case WHISTLES -> rightArm.setRotation(Mth.lerp(strong, rightArm.xRot, -1.9f), Mth.lerp(strong, rightArm.yRot, -0.5f), rightArm.zRot);
            }
        }

        private void slumped() {
            head.setRotation(0.85f, 0.25f, 0.3f);
            leftArm.setRotation(0.1f, 0, -0.12f);
            rightArm.setRotation(-0.15f, 0, 0.3f);
            leftLeg.setRotation(-1.5f, -0.35f, 0);
            rightLeg.setRotation(-1.45f, 0.2f, 0);
        }

        private void nodding(float age) {
            head.setRotation(0.75f + Mth.sin(age * 0.07f) * 0.06f, 0, 0.12f);
            leftArm.setRotation(-0.75f, 0.45f, 0);
            rightArm.setRotation(-0.75f, -0.45f, 0);
        }

        private void failing(float age) {
            float breath = Mth.sin(age * 0.09f) * 0.04f;
            head.xRot = head.xRot * 0.5f + 0.3f + breath;
            head.zRot = 0.08f;
            rightArm.setRotation(-0.95f + breath, -0.65f, 0);
            leftArm.setRotation(-0.1f, 0, -0.15f);
            leftLeg.setRotation(-1.5f, -0.3f, 0);
            rightLeg.setRotation(-1.2f, 0.25f, 0);
        }
    }

    @Override
    public boolean shouldRender(T entity, Frustum frustum, double x, double y, double z) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean behindUs = entity.getVehicle() != null && entity.getVehicle() == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
        return !behindUs && super.shouldRender(entity, frustum, x, y, z);
    }

    @Override
    protected void setupRotations(T entity, PoseStack pose, float bob, float yaw, float partial, float scale) {
        Posture now = posture.apply(entity);
        if (seated(now)) {
            pose.translate(0, -SEAT, 0);
        }
        if (entity instanceof Person person && person.who() == Person.Who.WATCHER && !seated(now) && CrowdMood.mood() == Crowd.Mood.CHEERS) {
            pose.translate(0, CrowdMood.strength() * JUMPS * Math.abs(Mth.sin((bob + person.getId()) * 0.35f)), 0);
        }
        super.setupRotations(entity, pose, bob, yaw, partial, scale);
        if (now == Posture.DEAD || now == Posture.DYING) {
            pose.translate(0, LEAN, LEAN);
            pose.mulPose(Axis.XP.rotationDegrees(-DYING_LEAN));
        }
    }

    @Override
    protected void scale(T entity, PoseStack pose, float partial) {
        super.scale(entity, pose, partial);
        float tall = size.apply(entity);
        pose.scale(tall, tall, tall);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return skin.apply(entity);
    }
}
