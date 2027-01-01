package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Duelist;
import io.github.roman16.wayfarer.castle.Duelist.Stance;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class DuelistRenderer extends HumanoidMobRenderer<Duelist, DuelistRenderer.Poses> {
    private static final ResourceLocation LORD = Wayfarer.id("textures/entity/lord.png");
    private static final double SEAT = 0.6;
    private static final float SHADOW = 0.5f;
    private static final float TILT = 17;

    DuelistRenderer(EntityRendererProvider.Context context) {
        super(context, new Poses(context), SHADOW);
        addLayer(new Crown(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(Duelist duelist) {
        return LORD;
    }

    @Override
    protected void setupRotations(Duelist duelist, PoseStack pose, float bob, float yaw, float partial, float scale) {
        if (duelist.stance() == Stance.BEATEN) {
            pose.translate(0, -SEAT, 0);
        }
        super.setupRotations(duelist, pose, bob, yaw, partial, scale);
        pose.mulPose(Axis.XP.rotationDegrees(-lean(duelist, partial)));
    }

    private static float into(Duelist duelist, float partial) {
        int ticks = duelist.stance().ticks();
        return ticks == 0 ? 1 : (float) Mth.smoothstep(Mth.clamp(duelist.stanceTicks(partial) / ticks, 0, 1));
    }

    private static float lean(Duelist duelist, float partial) {
        float into = into(duelist, partial);
        return switch (duelist.stance()) {
            case WINDS -> -10 * into;
            case CUTS -> 24;
            case OPEN -> 24 * (1 - into * into);
            case GRABS -> -8 * (1 - into);
            case SHOVES -> 18 * (1 - into);
            case GUARDS, BEATEN -> 0;
        };
    }

    static final class Crown extends RenderLayer<Duelist, Poses> {
        private final ItemInHandRenderer items;

        Crown(RenderLayerParent<Duelist, Poses> parent, ItemInHandRenderer items) {
            super(parent);
            this.items = items;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Duelist duelist, float swing, float swung, float partial, float age, float yaw, float pitch) {
            if (!duelist.crowned()) {
                return;
            }
            pose.pushPose();
            getParentModel().getHead().translateAndRotate(pose);
            pose.mulPose(Axis.ZP.rotationDegrees(duelist.slips() * TILT));
            CustomHeadLayer.translateToHead(pose, false);
            items.renderItem(duelist, new ItemStack(Things.CASTLE_SHARD_IN_HAND.get()), ItemDisplayContext.HEAD, false, pose, buffers, light);
            pose.popPose();
        }
    }

    static final class Poses extends PlayerModel<Duelist> {
        Poses(EntityRendererProvider.Context context) {
            super(context.bakeLayer(ModelLayers.PLAYER), false);
        }

        @Override
        public void setupAnim(Duelist duelist, float swing, float swung, float age, float yaw, float pitch) {
            riding = duelist.stance() == Stance.BEATEN;
            super.setupAnim(duelist, swing, swung, age, yaw, pitch);
            float into = into(duelist, age - duelist.tickCount);
            leftArm.setRotation(-1.05f, 0.75f, 0);
            switch (duelist.stance()) {
                case GUARDS -> rightArm.setRotation(-0.6f + Mth.sin(age * 0.12f) * 0.05f, -0.25f, 0.1f);
                case WINDS -> rightArm.setRotation(Mth.lerp(into, -0.6f, -2.9f), -0.2f, 0.25f * into);
                case CUTS -> rightArm.setRotation(Mth.lerp(into, -2.9f, -0.2f), -0.3f, 0);
                case OPEN -> {
                    rightArm.setRotation(Mth.lerp(into, 0.1f, -0.6f), -0.2f, 0.1f);
                    leftArm.setRotation(Mth.lerp(into, 0.3f, -1.05f), Mth.lerp(into, -0.3f, 0.75f), -0.2f * (1 - into));
                    head.xRot = Mth.lerp(into, 0.5f, head.xRot);
                }
                case GRABS -> {
                    leftArm.setRotation(Mth.lerp(into, -2.95f, -1.05f), Mth.lerp(into, -0.35f, 0.75f), 0.25f * (1 - into));
                    rightArm.setRotation(-0.1f, 0, 0.25f);
                    head.xRot = -0.25f * (1 - into);
                }
                case SHOVES -> {
                    leftArm.setRotation(-1.5f, 0.35f, 0);
                    rightArm.setRotation(-0.6f, -0.25f, 0.1f);
                }
                case BEATEN -> {
                    head.xRot = 0.35f;
                    leftArm.setRotation(-0.7f, 0.3f, 0);
                    rightArm.setRotation(-0.7f, -0.3f, 0);
                }
            }
            hat.copyFrom(head);
            jacket.copyFrom(body);
            leftPants.copyFrom(leftLeg);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            rightSleeve.copyFrom(rightArm);
        }
    }
}
