package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.GreatBell;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

final class GreatBellRenderer extends EntityRenderer<GreatBell> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Wayfarer.id("great_bell"), "main");
    private static final ResourceLocation BRONZE = Wayfarer.id("textures/entity/great_bell.png");
    private static final ResourceLocation GLOW = Wayfarer.id("textures/entity/great_bell_glow.png");
    private static final ResourceLocation HOT = Wayfarer.id("textures/entity/great_bell_hot.png");
    private static final float BURIED_TILT = 0.62f;
    private static final float HIGH = 3;
    private static final int HEIGHT = 48;
    private static final int SOFTEST = 3;
    private static final int SOFTENS_TICKS = 40;

    private final ModelPart bell;
    private final ModelPart clapper;

    GreatBellRenderer(EntityRendererProvider.Context context) {
        super(context);
        ModelPart root = context.bakeLayer(LAYER);
        bell = root.getChild("bell");
        clapper = root.getChild("clapper");
        shadowRadius = 1.4f;
    }

    static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("bell", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-22, -5, -22, 44, 5, 44)
                .texOffs(0, 49).addBox(-19, -12, -19, 38, 7, 38)
                .texOffs(0, 94).addBox(-16, -25, -16, 32, 13, 32)
                .texOffs(0, 139).addBox(-14, -37, -14, 28, 12, 28)
                .texOffs(112, 139).addBox(-11, -42, -11, 22, 5, 22)
                .texOffs(152, 49).addBox(-5, -45, -5, 10, 3, 10)
                .texOffs(192, 49).addBox(-3, -48, -3, 6, 3, 6), PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("clapper", CubeListBuilder.create().texOffs(176, 0).addBox(-2, 0, -2, 4, 30, 4).texOffs(192, 0).addBox(-5, 26, -5, 10, 9, 10), PartPose.offset(0, -34, 0));
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static float hot(GreatBell great, float partial) {
        int soft = great.soft();
        return soft == 0 ? 0 : Mth.lerp(Mth.clamp(great.softTicks(partial) / SOFTENS_TICKS, 0, 1), soft - 1, soft) / SOFTEST;
    }

    @Override
    public ResourceLocation getTextureLocation(GreatBell great) {
        return BRONZE;
    }

    @Override
    public void render(GreatBell great, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float hot = hot(great, partial);
        float melts = great.soft() >= SOFTEST ? Mth.clamp(great.softTicks(partial) / GreatBell.MELTS_TICKS, 0, 1) : 0;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-great.getYRot()));
        if (great.buried()) {
            pose.mulPose(Axis.ZP.rotation(BURIED_TILT));
            pose.mulPose(Axis.XP.rotation(BURIED_TILT / 2));
        }
        pose.translate(0, HIGH, 0);
        pose.mulPose(Axis.XP.rotation(great.swing(partial)));
        pose.scale(1 + hot * 0.05f - melts * 0.75f, 1 + hot * 0.1f - melts * 0.35f, 1 + hot * 0.05f - melts * 0.75f);
        pose.scale(1, -1, -1);
        pose.translate(0, HEIGHT / 16f, 0);
        clapper.xRot = -great.swing(partial) * 1.6f;
        int lit = hot > 0 ? LightTexture.FULL_BRIGHT : light;
        bell.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(BRONZE)), lit, OverlayTexture.NO_OVERLAY);
        clapper.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(BRONZE)), lit, OverlayTexture.NO_OVERLAY);
        float pulse = 0.75f + Mth.sin((great.tickCount + partial) * 0.08f) * 0.25f;
        bell.render(pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(1, pulse, pulse, pulse));
        if (hot > 0) {
            bell.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(HOT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.colorFromFloat(Math.min(1, 0.25f + hot * 0.8f), 1, 1, 1));
        }
        pose.popPose();
    }
}
