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
    private static final float STRIDE = 0.4f;
    private static final float TURNED = 180;
    private static final float TURN = Mth.TWO_PI;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final Flank left;
    private final ModelPart neck;
    private final Flank right;
    private int tint = OverlayTexture.NO_OVERLAY;

    DragonShape(EntityRendererProvider.Context context) {
        ModelPart root = context.bakeLayer(ModelLayers.ENDER_DRAGON);
        body = root.getChild("body");
        head = root.getChild("head");
        jaw = head.getChild("jaw");
        left = Flank.of(root, "left");
        neck = root.getChild("neck");
        right = Flank.of(root, "right");
    }

    record Bearing(float flap, float yaw, float pitch, float sits, float look, float jaw, float walk, Stand stand) {}

    private record Wings(float pitch, float sweep, float droop, float fold) {}

    private record Legs(float thigh, float shin, float foot, float splay) {}

    private record Spine(float[] down, float[] aside) {}

    enum Stand {
        CURLS(0, -0.25f, 0, new Wings(0.1f, -1.15f, -0.12f, 2.2f), new Legs(-1.15f, 2.65f, -1.5f, 0.25f), new Legs(-1.35f, -0.2f, 1.5f, 0.12f), new Spine(new float[] {0.12f, 0.1f, 0.02f, 0, 0}, new float[] {0.36f, 0.72f, 1.08f, 1.44f, 1.8f}),
                0.04f, 2.15f, 0.2f, 12, new Spine(new float[] {0.35f, 0.35f, 0.35f, 0, 0, 0, 0, 0, 0, 0, 0, 0}, curl(0.27f))),
        FALLEN(0, -0.25f, 0, new Wings(0.05f, -0.45f, 0.2f, 0.35f), new Legs(-1.15f, 2.65f, -1.5f, 0.5f), new Legs(-1.35f, -0.2f, 1.5f, 0.45f), new Spine(new float[] {0.1f, 0.12f, 0.1f, 0.03f, 0}, new float[] {-0.15f, -0.3f, -0.4f, -0.45f, -0.45f}),
                0.02f, -0.6f, 0.1f, 12, new Spine(new float[] {0.35f, 0.35f, 0.35f, 0, 0, 0, 0, 0, 0, 0, 0, 0}, curl(-0.12f))),
        LIES(0, -0.25f, 0, new Wings(0.1f, -1.15f, -0.12f, 2.2f), new Legs(-1.15f, 2.65f, -1.5f, 0.25f), new Legs(-1.35f, -0.2f, 1.5f, 0.12f), new Spine(new float[] {-0.5f, -0.25f, 0.25f, 0.5f, 0.35f}, new float[5]),
                0.04f, 0, 0.35f, 12, new Spine(new float[] {0.35f, 0.35f, 0.35f, 0, 0, 0, 0, 0, 0, 0, 0, 0}, curl(0.1f))),
        PROWLS(0.16f, -1.55f, 0, new Wings(0.3f, -0.8f, -0.55f, 1.7f), new Legs(0.35f, 0.6f, -0.95f, 0.25f), new Legs(0.45f, -0.5f, 0.2f, 0.1f), new Spine(new float[] {-0.35f, 0.1f, 0.35f, 0.35f, 0.15f}, new float[5]),
                0.2f, 0, 0.8f, 10, new Spine(new float[] {0.1f, 0.25f, 0.4f, 0.45f, 0.4f, 0.3f, 0.2f, 0.1f, 0, 0, 0, 0}, new float[12])),
        SITS(0.72f, -1.15f, 0.4f, new Wings(0.35f, -0.95f, -0.75f, 1.9f), new Legs(0.15f, 0.55f, -1.2f, 0.3f), new Legs(0.25f, -0.35f, 0.82f, 0), new Spine(new float[] {-0.48f, -0.23f, 0.27f, 0.82f, 1.22f}, new float[5]),
                1.02f, 0, 1, 10, new Spine(new float[] {-0.22f, 0.03f, 0.28f, 0.48f, 0.58f, 0.63f, 0.63f, 0.58f, 0.48f, 0.33f, 0.18f, -0.02f}, new float[12]));

        private final float tilt;
        private final float up;
        private final float back;
        private final Wings wings;
        private final Legs hind;
        private final Legs front;
        private final Spine neck;
        private final float nods;
        private final float turned;
        private final float follows;
        private final float rump;
        private final Spine tail;

        Stand(float tilt, float up, float back, Wings wings, Legs hind, Legs front, Spine neck, float nods, float turned, float follows, float rump, Spine tail) {
            this.tilt = tilt;
            this.up = up;
            this.back = back;
            this.wings = wings;
            this.hind = hind;
            this.front = front;
            this.neck = neck;
            this.nods = nods;
            this.turned = turned;
            this.follows = follows;
            this.rump = rump;
            this.tail = tail;
        }

        private static float[] curl(float each) {
            float[] bends = new float[12];
            for (int bone = 0; bone < bends.length; bone++) {
                bends[bone] = -each * bone;
            }
            return bends;
        }
    }

    private record Flank(ModelPart wing, ModelPart wingTip, ModelPart frontLeg, ModelPart frontTip, ModelPart frontFoot, ModelPart hindLeg, ModelPart hindTip, ModelPart hindFoot) {
        static Flank of(ModelPart root, String side) {
            ModelPart wing = root.getChild(side + "_wing");
            ModelPart front = root.getChild(side + "_front_leg");
            ModelPart hind = root.getChild(side + "_hind_leg");
            ModelPart frontTip = front.getChild(side + "_front_leg_tip");
            ModelPart hindTip = hind.getChild(side + "_hind_leg_tip");
            return new Flank(wing, wing.getChild(side + "_wing_tip"), front, frontTip, frontTip.getChild(side + "_front_foot"), hind, hindTip, hindTip.getChild(side + "_hind_foot"));
        }

        void pose(Stand stand, float bob, float beat, float sits, float way, float walk) {
            float step = Mth.sin(walk) * STRIDE * way * sits;
            wing.xRot = Mth.lerp(sits, 0.125f - Mth.cos(beat) * 0.2f, stand.wings.pitch());
            wing.yRot = way * Mth.lerp(sits, -0.25f, stand.wings.sweep());
            wing.zRot = way * Mth.lerp(sits, -(Mth.sin(beat) + 0.125f) * 0.8f, stand.wings.droop());
            wingTip.zRot = way * Mth.lerp(sits, (Mth.sin(beat + 2) + 0.5f) * 0.75f, stand.wings.fold());
            hindLeg.xRot = Mth.lerp(sits, 1 + bob, stand.hind.thigh()) + step;
            hindTip.xRot = Mth.lerp(sits, 0.5f + bob, stand.hind.shin()) - Math.max(0, -step) * 0.6f;
            hindFoot.xRot = Mth.lerp(sits, 0.75f + bob, stand.hind.foot());
            hindLeg.yRot = -way * sits * stand.hind.splay();
            frontLeg.xRot = Mth.lerp(sits, 1.3f + bob, stand.front.thigh()) - step;
            frontTip.xRot = Mth.lerp(sits, -0.5f - bob, stand.front.shin());
            frontFoot.xRot = Mth.lerp(sits, 0.75f + bob, stand.front.foot());
            frontLeg.yRot = way * sits * stand.front.splay();
        }

        void render(PoseStack pose, VertexConsumer buffer, int light, int tint) {
            wing.render(pose, buffer, light, tint);
            frontLeg.render(pose, buffer, light, tint);
            hindLeg.render(pose, buffer, light, tint);
        }
    }

    void tints(int overlay) {
        tint = overlay;
    }

    void render(Bearing bearing, PoseStack pose, MultiBufferSource buffers, int light) {
        render(bearing, pose, buffers, light, true);
    }

    void render(Bearing bearing, PoseStack pose, MultiBufferSource buffers, int light, boolean awake) {
        Stand stand = bearing.stand();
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
        pose.translate(0, Mth.lerp(sits, bob - 2, stand.up), Mth.lerp(sits, -3, stand.back));
        pose.mulPose(Axis.XP.rotation(Mth.lerp(sits, bob * 2 * Mth.DEG_TO_RAD, -stand.tilt)));
        left.pose(stand, bob * 0.1f, beat, sits, 1, bearing.walk());
        right.pose(stand, bob * 0.1f, beat, sits, -1, bearing.walk());
        jaw.xRot = Math.max(bearing.jaw(), (Mth.sin(beat) + 1) * 0.2f * (1 - sits * 0.75f));
        parts(bearing, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)), light);
        parts(bearing, pose, buffers.getBuffer(SCAR), light);
        if (awake) {
            parts(bearing, pose, buffers.getBuffer(EYE), light);
        }
        pose.popPose();
    }

    private void parts(Bearing bearing, PoseStack pose, VertexConsumer buffer, int light) {
        Stand stand = bearing.stand();
        float beat = bearing.flap() * TURN;
        float sits = bearing.sits();
        float look = bearing.look() * Mth.DEG_TO_RAD * stand.follows;
        int bones = stand.neck.down().length;
        float x = 0;
        float y = 20;
        float z = -12;
        for (int bone = 0; bone < bones; bone++) {
            neck.xRot = Mth.lerp(sits, Mth.cos(bone * 0.45f + beat) * 0.15f, stand.neck.down()[bone] + Mth.sin(beat * 0.5f + bone * 0.5f) * 0.03f * stand.follows);
            neck.yRot = sits * (stand.neck.aside()[bone] + look * (bone + 1) / (bones + 1));
            neck.zRot = 0;
            neck.setPos(x, y, z);
            y += Mth.sin(neck.xRot) * BONE;
            z -= Mth.cos(neck.yRot) * Mth.cos(neck.xRot) * BONE;
            x -= Mth.sin(neck.yRot) * Mth.cos(neck.xRot) * BONE;
            neck.render(pose, buffer, light, tint);
        }
        head.setPos(x, y, z);
        head.setRotation(sits * (stand.nods + Mth.sin(beat * 0.5f) * 0.04f * stand.follows), sits * (stand.turned + look), 0);
        head.render(pose, buffer, light, tint);
        body.render(pose, buffer, light, tint);
        left.render(pose, buffer, light, tint);
        right.render(pose, buffer, light, tint);
        x = 0;
        y = Mth.lerp(sits, 10, stand.rump);
        z = 60;
        float sways = 0;
        for (int bone = 0; bone < stand.tail.down().length; bone++) {
            sways += Mth.sin(bone * 0.45f + beat) * 0.05f;
            neck.xRot = Mth.lerp(sits, sways, stand.tail.down()[bone] + sways * 0.3f * (stand.tilt > 0 ? 1 : 0));
            neck.yRot = Mth.PI + sits * (stand.tail.aside()[bone] + Mth.sin(beat * 0.25f) * bone * 0.03f * stand.follows);
            neck.zRot = 0;
            neck.setPos(x, y, z);
            y += Mth.sin(neck.xRot) * BONE;
            z -= Mth.cos(neck.yRot) * Mth.cos(neck.xRot) * BONE;
            x -= Mth.sin(neck.yRot) * Mth.cos(neck.xRot) * BONE;
            neck.render(pose, buffer, light, tint);
        }
    }
}
