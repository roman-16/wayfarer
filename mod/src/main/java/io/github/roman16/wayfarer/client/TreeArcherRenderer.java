package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.TreeArcher;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

final class TreeArcherRenderer extends HumanoidMobRenderer<TreeArcher, PlayerModel<TreeArcher>> {
    private static final ResourceLocation SKIN = Wayfarer.id("textures/entity/tree_archer.png");
    private static final float SHADOW = 0.5f;

    TreeArcherRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), SHADOW);
    }

    @Override
    public void render(TreeArcher archer, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        model.rightArmPose = switch (archer.stance()) {
            case DRAWS -> HumanoidModel.ArmPose.BOW_AND_ARROW;
            case FIGHTS, LEAPS, RESTS -> HumanoidModel.ArmPose.ITEM;
        };
        super.render(archer, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(TreeArcher archer) {
        return SKIN;
    }
}
