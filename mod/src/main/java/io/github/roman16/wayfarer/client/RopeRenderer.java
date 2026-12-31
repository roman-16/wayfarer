package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.jungle.Rope;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

final class RopeRenderer extends EntityRenderer<Rope> {
    private static final ResourceLocation TWINE = Wayfarer.id("textures/entity/rope.png");

    RopeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Rope rope) {
        return TWINE;
    }

    @Override
    public void render(Rope rope, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        rope.owner().ifPresent(owner -> Chains.draw(pose, buffers, TWINE, HookRenderer.hand(owner, partial).subtract(rope.position()), Vec3.ZERO, light));
        super.render(rope, yaw, partial, pose, buffers, light);
    }
}
