package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.coast.Bertha;
import net.minecraft.client.model.SalmonModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class BerthaRenderer extends MobRenderer<Bertha, SalmonModel<Bertha>> {
    private static final ResourceLocation SKIN = Wayfarer.id("textures/entity/bertha.png");
    private static final float FAT = 1.9f;
    private static final float LONG = 1.55f;
    private static final float SHADOW = 0.6f;
    private static final float WAGS = 3.5f;

    BerthaRenderer(EntityRendererProvider.Context context) {
        super(context, new SalmonModel<>(context.bakeLayer(ModelLayers.SALMON)), SHADOW);
    }

    @Override
    public ResourceLocation getTextureLocation(Bertha bertha) {
        return SKIN;
    }

    @Override
    protected void scale(Bertha bertha, PoseStack pose, float partial) {
        pose.scale(FAT, FAT, LONG);
    }

    @Override
    protected void setupRotations(Bertha bertha, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(bertha, pose, bob, yaw, partial, scale);
        pose.mulPose(Axis.YP.rotationDegrees(WAGS * Mth.sin(0.35f * bob)));
        if (!bertha.isInWater()) {
            pose.translate(0.2f, 0.1f, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(90));
        }
    }
}
