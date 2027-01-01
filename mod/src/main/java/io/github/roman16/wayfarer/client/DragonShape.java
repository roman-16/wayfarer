package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Wayfarer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class DragonShape {
    static final ResourceLocation SKIN = ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon.png");
    private static final RenderType EYE = RenderType.eyes(Wayfarer.id("textures/entity/dragon_eye.png"));
    private static final RenderType SCAR = RenderType.entityCutoutNoCull(Wayfarer.id("textures/entity/dragon_scar.png"));
    private static final float BONE = 10;
    private static final float TILT = 0.72f;
    private static final float TURNED = 180;
    private static final float TURN = Mth.TWO_PI;
    private static final float[] NECK = {-1.2f, -0.95f, -0.45f, 0.1f, 0.5f};
    private static final float[] TAIL = {0.5f, 0.75f, 1, 1.2f, 1.3f, 1.35f, 1.35f, 1.3f, 1.2f, 1.05f, 0.9f, 0.7f};

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final Flank left;
    private final ModelPart neck;
    private final Flank right;

    DragonShape(EntityRendererProvider.Context context) {
        ModelPart root = context.bakeLayer(ModelLayers.ENDER_DRAGON);
        body = root.getChild("body");
        head = root.getChild("head");
        jaw = head.getChild("jaw");
        left = Flank.of(root, "left");
        neck = root.getChild("neck");
        right = Flank.of(root, "right");
    }

    record Bearing(float flap, float yaw, float pitch, float sits, float look, float jaw) {}

    private record Flank(ModelPart wing, ModelPart wingTip, ModelPart frontLeg, ModelPart frontTip, ModelPart frontFoot, ModelPart hindLeg, ModelPart hindTip, ModelPart hindFoot) {
        static Flank of(ModelPart root, String side) {
            ModelPart wing = root.getChild(side + "_wing");
            ModelPart front = root.getChild(side + "_front_leg");
            ModelPart hind = root.getChild(side + "_hind_leg");
            ModelPart frontTip = front.getChild(side + "_front_leg_tip");
            ModelPart hindTip = hind.getChild(side + "_hind_leg_tip");
            return new Flank(wing, wing.getChild(side + "_wing_tip"), front, frontTip, frontTip.getChild(side + "_front_foot"), hind, hindTip, hindTip.getChild(side + "_hind_foot"));
        }

        void pose(float bob, float beat, float sits, float way) {
            wing.xRot = Mth.lerp(sits, 0.125f - Mth.cos(beat) * 0.2f, 0.35f);
            wing.yRot = way * Mth.lerp(sits, -0.25f, -0.95f);
            wing.zRot = way * Mth.lerp(sits, -(Mth.sin(beat) + 0.125f) * 0.8f, -0.75f);
            wingTip.zRot = way * Mth.lerp(sits, (Mth.sin(beat + 2) + 0.5f) * 0.75f, 1.9f);
            hindLeg.xRot = Mth.lerp(sits, 1 + bob, 0.15f);
            hindTip.xRot = Mth.lerp(sits, 0.5f + bob, 0.55f);
            hindFoot.xRot = Mth.lerp(sits, 0.75f + bob, -1.2f);
            frontLeg.xRot = Mth.lerp(sits, 1.3f + bob, 0.25f);
            frontTip.xRot = Mth.lerp(sits, -0.5f - bob, -0.35f);
            frontFoot.xRot = Mth.lerp(sits, 0.75f + bob, 0.82f);
            hindLeg.yRot = -way * sits * 0.3f;
        }

        void render(PoseStack pose, VertexConsumer buffer, int light) {
            wing.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
            frontLeg.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
            hindLeg.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        }
    }

    void render(Bearing bearing, PoseStack pose, MultiBufferSource buffers, int light) {
        float beat = bearing.flap() * TURN;
        float sits = bearing.sits();
        float lifts = Mth.sin(beat - 1) + 1;
        float bob = (lifts * lifts + lifts * 2) * 0.05f * (1 - sits);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-bearing.yaw() - TURNED));
        pose.mulPose(Axis.XP.rotationDegrees(-bearing.pitch() * (1 - sits)));
        pose.translate(0, 0, 1 - sits);
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501f, 0);
        pose.translate(0, Mth.lerp(sits, bob - 2, -1.15f), Mth.lerp(sits, -3, 0.4f));
        pose.mulPose(Axis.XP.rotation(Mth.lerp(sits, bob * 2 * Mth.DEG_TO_RAD, -TILT)));
        left.pose(bob * 0.1f, beat, sits, 1);
        right.pose(bob * 0.1f, beat, sits, -1);
        jaw.xRot = Math.max(bearing.jaw(), (Mth.sin(beat) + 1) * 0.2f * (1 - sits * 0.75f));
        parts(bearing, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)), light);
        parts(bearing, pose, buffers.getBuffer(SCAR), light);
        parts(bearing, pose, buffers.getBuffer(EYE), light);
        pose.popPose();
    }

    private void parts(Bearing bearing, PoseStack pose, VertexConsumer buffer, int light) {
        float beat = bearing.flap() * TURN;
        float sits = bearing.sits();
        float look = bearing.look() * Mth.DEG_TO_RAD * sits;
        float x = 0;
        float y = 20;
        float z = -12;
        for (int bone = 0; bone < NECK.length; bone++) {
            neck.xRot = Mth.lerp(sits, Mth.cos(bone * 0.45f + beat) * 0.15f, NECK[bone] + TILT + Mth.sin(beat * 0.5f + bone * 0.5f) * 0.03f);
            neck.yRot = look * (bone + 1) / (NECK.length + 1);
            neck.zRot = 0;
            neck.setPos(x, y, z);
            y += Mth.sin(neck.xRot) * BONE;
            z -= Mth.cos(neck.yRot) * Mth.cos(neck.xRot) * BONE;
            x -= Mth.sin(neck.yRot) * Mth.cos(neck.xRot) * BONE;
            neck.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        }
        head.setPos(x, y, z);
        head.setRotation(sits * (TILT + 0.3f + Mth.sin(beat * 0.5f) * 0.04f), look, 0);
        head.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        body.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        left.render(pose, buffer, light);
        right.render(pose, buffer, light);
        x = 0;
        y = 10;
        z = 60;
        float sways = 0;
        for (int bone = 0; bone < TAIL.length; bone++) {
            sways += Mth.sin(bone * 0.45f + beat) * 0.05f;
            neck.xRot = Mth.lerp(sits, sways, TAIL[bone] - TILT + sways * 0.3f);
            neck.yRot = Mth.PI + sits * Mth.sin(beat * 0.25f) * bone * 0.03f;
            neck.zRot = 0;
            neck.setPos(x, y, z);
            y += Mth.sin(neck.xRot) * BONE;
            z -= Mth.cos(neck.yRot) * Mth.cos(neck.xRot) * BONE;
            x -= Mth.sin(neck.yRot) * Mth.cos(neck.xRot) * BONE;
            neck.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        }
    }
}
