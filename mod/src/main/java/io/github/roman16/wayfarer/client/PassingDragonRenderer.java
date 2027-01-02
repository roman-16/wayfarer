package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

final class PassingDragonRenderer extends EntityRenderer<PassingDragon> {
    private static final float BEAT = 0.045f;

    private final DragonShape shape;

    PassingDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        shape = new DragonShape(context);
    }

    @Override
    public boolean shouldRender(PassingDragon dragon, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(PassingDragon dragon, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        shape.render(new DragonShape.Bearing((dragon.tickCount + partial) * BEAT, dragon.getYRot(), 0, 0, 0, 0, 0, DragonShape.Stand.SITS), pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(PassingDragon dragon) {
        return DragonShape.SKIN;
    }
}
