package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.dragon.LuredDragon;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class LuredDragonRenderer extends EntityRenderer<LuredDragon> {
    private static final float BEAT = 0.045f;
    private static final float BREATH = 0.012f;
    private static final float GAPE = 0.9f;
    private static final float TURNS = 0.07f;
    private static final int GAPES_FOR = 8;
    private static final int GAPES_TICKS = 40;
    private static final int RISES_TICKS = 24;

    private final WeakHashMap<LuredDragon, Head> heads = new WeakHashMap<>();
    private final DragonShape shape;

    LuredDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        shape = new DragonShape(context);
    }

    private static final class Head {
        private float at;
        private float looks;
        private float beat;

        void turn(float now, float wanted, float pace) {
            float passed = Mth.clamp(now - at, 0, 4);
            at = now;
            looks += (wanted - looks) * Math.min(1, passed * TURNS);
            beat += passed * pace;
        }
    }

    private static float sits(LuredDragon dragon, float partial) {
        float ticks = dragon.actTicks(partial);
        return (float) switch (dragon.act()) {
            case SITS -> 1;
            case LANDS -> Mth.smoothstep(Mth.clamp((ticks / LuredDragon.LANDS_TICKS - 0.55) / 0.45, 0, 1));
            case LEAVES -> 1 - Mth.smoothstep(Mth.clamp(ticks / RISES_TICKS, 0, 1));
            case CIRCLES, DIVES -> 0;
        };
    }

    @Override
    public boolean shouldRender(LuredDragon dragon, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(LuredDragon dragon, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float sits = dragon.act() == LuredDragon.Act.LEAVES && !dragon.sat() ? 0 : sits(dragon, partial);
        Head head = heads.computeIfAbsent(dragon, key -> new Head());
        head.turn(dragon.tickCount + partial, sits > 0 ? dragon.look() : 0, Mth.lerp(sits, BEAT, BREATH));
        float gape = dragon.act() == LuredDragon.Act.DIVES ? GAPE * Mth.clamp((dragon.actTicks(partial) - GAPES_TICKS) / GAPES_FOR, 0, 1) : 0;
        shape.render(new DragonShape.Bearing(head.beat, Mth.rotLerp(partial, dragon.yRotO, dragon.getYRot()), Mth.lerp(partial, dragon.xRotO, dragon.getXRot()), sits, head.looks, gape), pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(LuredDragon dragon) {
        return DragonShape.SKIN;
    }
}
