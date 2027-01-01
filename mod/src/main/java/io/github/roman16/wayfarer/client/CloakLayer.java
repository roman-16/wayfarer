package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class CloakLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation CLOTH = Wayfarer.id("textures/entity/glider.png");
    private static final float LIFTS = 1.35f;
    private static final float SPREADS = 1.2f;
    private final ModelPart left;
    private final ModelPart right;

    CloakLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(0, 0).addBox(-14, 0, 0, 14, 22, 1), PartPose.offset(1, 0, 2.2f));
        root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 0).mirror().addBox(0, 0, 0, 14, 22, 1), PartPose.offset(-1, 0, 2.2f));
        ModelPart baked = LayerDefinition.create(mesh, 32, 32).bakeRoot();
        left = baked.getChild("left");
        right = baked.getChild("right");
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float swung, float partial, float age, float yaw, float pitch) {
        if (!Movers.does(player, Motion.GLIDES)) {
            return;
        }
        float breath = Mth.sin(age * 0.35f) * 0.06f;
        left.setRotation(LIFTS + breath, 0, -SPREADS + LIFTS - breath);
        right.setRotation(LIFTS + breath, 0, SPREADS - LIFTS + breath);
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(CLOTH));
        left.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        right.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
