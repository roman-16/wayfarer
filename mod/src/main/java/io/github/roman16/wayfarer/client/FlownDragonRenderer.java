package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class FlownDragonRenderer extends EntityRenderer<FlownDragon> {
    private static final float BEAT = 0.04f;

    private final DragonShape shape;

    FlownDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        shape = new DragonShape(context);
    }

    @Override
    public boolean shouldRender(FlownDragon dragon, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(FlownDragon dragon, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        shape.render(new DragonShape.Bearing((dragon.tickCount + partial) * BEAT, Mth.rotLerp(partial, dragon.yRotO, dragon.getYRot()), Mth.lerp(partial, dragon.xRotO, dragon.getXRot()), 0, 0, 0, 0, DragonShape.Stand.SITS), pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FlownDragon dragon) {
        return DragonShape.SKIN;
    }
}
