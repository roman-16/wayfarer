package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.PathfinderMob;

final class FolkRenderer<T extends PathfinderMob> extends HumanoidMobRenderer<T, PlayerModel<T>> {
    private static final double SEAT = 0.6;
    private static final float SHADOW = 0.5f;

    private final Function<T, ResourceLocation> skin;
    private final Predicate<T> low;

    FolkRenderer(EntityRendererProvider.Context context, Function<T, ResourceLocation> skin, Predicate<T> low) {
        super(context, new Sitting<>(context, low), SHADOW);
        this.skin = skin;
        this.low = low;
    }

    private static final class Sitting<T extends PathfinderMob> extends PlayerModel<T> {
        private final Predicate<T> low;

        Sitting(EntityRendererProvider.Context context, Predicate<T> low) {
            super(context.bakeLayer(ModelLayers.PLAYER), false);
            this.low = low;
        }

        @Override
        public void setupAnim(T entity, float swing, float swung, float age, float yaw, float pitch) {
            riding |= low.test(entity);
            super.setupAnim(entity, swing, swung, age, yaw, pitch);
        }
    }

    @Override
    protected void setupRotations(T entity, PoseStack pose, float bob, float yaw, float partial, float scale) {
        if (low.test(entity)) {
            pose.translate(0, -SEAT, 0);
        }
        super.setupRotations(entity, pose, bob, yaw, partial, scale);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return skin.apply(entity);
    }
}
