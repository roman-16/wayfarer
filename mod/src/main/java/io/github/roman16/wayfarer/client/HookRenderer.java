package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.walk.Hook;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class HookRenderer extends EntityRenderer<Hook> {
    private static final double HAND_ASIDE = 0.35;
    private static final double HAND_DOWN = 0.5;
    private static final int DIAGONAL = 45;

    private final ItemRenderer items;

    HookRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemRenderer();
    }

    @Override
    public ResourceLocation getTextureLocation(Hook hook) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(Hook hook, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        hook.owner().ifPresent(owner -> {
            Vec3 at = hook.getPosition(partial);
            Vec3 hand = hand(owner, partial).subtract(at);
            Chains.draw(pose, buffers, Chains.LINKS, hand, Vec3.ZERO, light);
            Vec3 way = hand.scale(-1).normalize();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(way.x, way.z) - Mth.HALF_PI));
            pose.mulPose(Axis.ZP.rotation((float) Math.asin(way.y)));
            pose.mulPose(Axis.ZP.rotationDegrees(-DIAGONAL));
            items.renderStatic(new ItemStack(Things.HARPOON.get()), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, hook.level(), hook.getId());
            pose.popPose();
        });
        super.render(hook, yaw, partial, pose, buffers, light);
    }

    static Vec3 hand(Player owner, float partial) {
        Vec3 side = Vec3.directionFromRotation(0, owner.getViewYRot(partial) + 90);
        return owner.getEyePosition(partial).add(side.scale(HAND_ASIDE)).add(Vec3.directionFromRotation(0, owner.getViewYRot(partial)).scale(HAND_ASIDE)).subtract(0, HAND_DOWN, 0);
    }
}
