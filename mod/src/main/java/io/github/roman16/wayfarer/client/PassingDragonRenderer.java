package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

final class PassingDragonRenderer extends EntityRenderer<PassingDragon> {
    private static final float BEAT = 0.045f;
    private static final float TURNED = 180;

    private final EnderDragonRenderer dragon;
    private final WeakHashMap<PassingDragon, EnderDragon> shapes = new WeakHashMap<>();

    PassingDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.dragon = new EnderDragonRenderer(context);
    }

    @Override
    public boolean shouldRender(PassingDragon passing, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(PassingDragon passing, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        EnderDragon shape = shapes.computeIfAbsent(passing, key -> new EnderDragon(EntityType.ENDER_DRAGON, key.level()));
        float facing = passing.getYRot() + TURNED;
        shape.setYRot(facing);
        shape.yRotO = facing;
        shape.setPos(passing.position());
        for (double[] spot : shape.positions) {
            spot[0] = facing;
            spot[1] = passing.getY();
        }
        shape.posPointer = 0;
        shape.tickCount = passing.tickCount;
        shape.oFlapTime = passing.tickCount * BEAT;
        shape.flapTime = (passing.tickCount + 1) * BEAT;
        dragon.render(shape, facing, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(PassingDragon passing) {
        return dragon.getTextureLocation(shapes.get(passing));
    }
}
