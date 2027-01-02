package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.end.LastDragon;
import io.github.roman16.wayfarer.end.LastDragon.Stance;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class LastDragonRenderer extends EntityRenderer<LastDragon> {
    private static final float BEAT = 0.045f;
    private static final float BREATH = 0.014f;
    private static final float GAPE = 0.95f;
    private static final float LUNGE = 1.8f;
    private static final float STRIDES = 1.1f;
    private static final float TURNS = 0.12f;
    private static final int CLOSES_TICKS = 40;
    private static final int RISES_TICKS = 22;
    private final WeakHashMap<LastDragon, Motion> motions = new WeakHashMap<>();
    private final DragonShape shape;

    LastDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        shape = new DragonShape(context);
    }

    private static final class Motion {
        private float at;
        private float beat;
        private float looks;
        private Vec3 stood = Vec3.ZERO;
        private float walk;

        void goes(LastDragon dragon, float now, float pace, Vec3 stands) {
            float passed = Mth.clamp(now - at, 0, 4);
            at = now;
            beat += passed * pace;
            looks += (dragon.look() - looks) * Math.min(1, passed * TURNS);
            walk += Math.min(1, (float) stands.subtract(stood).horizontalDistance()) * STRIDES;
            stood = stands;
        }
    }

    private static float sits(LastDragon dragon, float partial) {
        float ticks = dragon.stanceTicks(partial);
        return (float) switch (dragon.stance()) {
            case FLIES, DIVES, LEAVES -> 0;
            case LANDS -> Mth.smoothstep(Mth.clamp((ticks / Stance.LANDS.ticks() - 0.55) / 0.45, 0, 1));
            case RISES -> 1 - Mth.smoothstep(Mth.clamp(ticks / RISES_TICKS, 0, 1));
            case PROWLS, BITES, BREATHES, SWEEPS, HOLDS, FALLS, LIES, DIES -> 1;
        };
    }

    private static float gape(LastDragon dragon, float ticks) {
        return switch (dragon.stance()) {
            case BITES -> GAPE * Mth.clamp(ticks / 9, 0, 1) * (ticks > 13 ? Math.max(0, 1 - (ticks - 13) / 3) : 1);
            case BREATHES -> GAPE * Mth.clamp((ticks - 16) / 6, 0, 1) * Mth.clamp((56 - ticks) / 5, 0, 1);
            case DIVES -> GAPE * Mth.clamp((ticks - 10) / 10, 0, 1);
            default -> 0;
        };
    }

    private static DragonShape.Stand stand(LastDragon dragon, float ticks) {
        return switch (dragon.stance()) {
            case LIES, DIES -> DragonShape.Stand.FALLEN;
            case FALLS -> ticks > Stance.FALLS.ticks() / 2f ? DragonShape.Stand.FALLEN : DragonShape.Stand.PROWLS;
            case HOLDS -> DragonShape.Stand.SITS;
            default -> DragonShape.Stand.PROWLS;
        };
    }

    @Override
    public boolean shouldRender(LastDragon dragon, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(LastDragon dragon, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float ticks = dragon.stanceTicks(partial);
        float sits = sits(dragon, partial);
        Motion motion = motions.computeIfAbsent(dragon, key -> new Motion());
        motion.goes(dragon, dragon.tickCount + partial, dragon.stance() == Stance.DIES ? 0 : Mth.lerp(sits, BEAT, BREATH), dragon.getPosition(partial));
        float turned = Mth.rotLerp(partial, dragon.yRotO, dragon.getYRot());
        pose.pushPose();
        if (dragon.stance() == Stance.BITES) {
            Vec3 lunge = Vec3.directionFromRotation(0, turned).scale(LUNGE * Mth.sin(Mth.clamp((ticks - 7) / 14, 0, 1) * Mth.PI));
            pose.translate(lunge.x, 0, lunge.z);
        } else if (dragon.stance() == Stance.SWEEPS) {
            turned += 360 * (float) Mth.smoothstep(Mth.clamp((ticks - 10) / 16, 0, 1));
        }
        shape.tints(OverlayTexture.pack(0, dragon.hurtTime > 0));
        shape.render(new DragonShape.Bearing(motion.beat, turned, Mth.lerp(partial, dragon.xRotO, dragon.getXRot()), sits, motion.looks, gape(dragon, ticks), motion.walk, stand(dragon, ticks)), pose, buffers, light, dragon.stance() != Stance.DIES || ticks < CLOSES_TICKS);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(LastDragon dragon) {
        return DragonShape.SKIN;
    }
}
