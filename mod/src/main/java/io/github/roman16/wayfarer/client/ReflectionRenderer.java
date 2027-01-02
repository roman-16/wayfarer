package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.end.Reflection;
import io.github.roman16.wayfarer.end.Reflection.Stance;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class ReflectionRenderer extends HumanoidMobRenderer<Reflection, PlayerModel<Reflection>> {
    private static final float SCALE = 0.9375f;
    private static final float SHADOW = 0.5f;
    private static final float SUNK = 0.0625f;
    private static final double PLAYER_AND_BANK = 2.75;
    private static final double STEP = 0.25;
    private static final int BRIGHT = 0x00B000B0;
    private static final int TALL = 256;
    private final PlayerModel<Reflection> slim;
    private final PlayerModel<Reflection> wide;

    ReflectionRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), SHADOW);
        slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        wide = model;
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    private static PlayerSkin skin(Reflection reflection) {
        return reflection.owner().map(id -> Optional.ofNullable(Minecraft.getInstance().getConnection()).map(connection -> connection.getPlayerInfo(id)).map(PlayerInfo::getSkin).orElseGet(() -> DefaultPlayerSkin.get(id))).orElseGet(() -> DefaultPlayerSkin.get(reflection.getUUID()));
    }

    @Override
    public ResourceLocation getTextureLocation(Reflection reflection) {
        return skin(reflection).texture();
    }

    @Override
    protected RenderType getRenderType(Reflection reflection, boolean visible, boolean translucent, boolean glowing) {
        return RenderType.entityTranslucent(getTextureLocation(reflection));
    }

    @Override
    public boolean shouldRender(Reflection reflection, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    protected void scale(Reflection reflection, PoseStack pose, float partial) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    private static float climbs(Reflection reflection, float partial) {
        return (float) Mth.smoothstep(Mth.clamp(reflection.stanceTicks(partial) / Stance.CLIMBS.ticks(), 0, 1));
    }

    @Override
    protected void setupRotations(Reflection reflection, PoseStack pose, float bob, float yaw, float partial, float scale) {
        if (reflection.stance().under()) {
            pose.translate(0, -SUNK, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            super.setupRotations(reflection, pose, bob, -yaw, partial, scale);
            return;
        }
        if (reflection.stance() == Stance.CLIMBS) {
            pose.translate(0, (climbs(reflection, partial) - 1) * 2, 0);
        }
        super.setupRotations(reflection, pose, bob, yaw, partial, scale);
    }

    @Override
    public void render(Reflection reflection, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        model = skin(reflection).model() == PlayerSkin.Model.SLIM ? slim : wide;
        super.render(reflection, yaw, partial, pose, buffers, reflection.stance().under() ? BRIGHT : light);
        float left = reflection.stance() == Stance.BEATEN ? 0 : 1 - reflection.ways() / (float) Balance.get().reflection().ways();
        if (left <= 0) {
            return;
        }
        boolean under = reflection.stance().under();
        long time = reflection.level().getGameTime();
        pose.pushPose();
        if (under) {
            pose.mulPose(Axis.ZP.rotationDegrees(180));
        } else if (reflection.stance() == Stance.CLIMBS) {
            pose.translate(0, (climbs(reflection, partial) - 1) * 2, 0);
        }
        pose.translate(-0.5, 2, -0.5);
        if (under) {
            double seen = Math.max(0, deep(reflection) - PLAYER_AND_BANK);
            int tall = (int) Math.ceil(seen);
            pose.scale(1, (float) (seen / Math.max(1, tall)), 1);
            NinthBeam.shine(pose, buffers, partial, time, tall);
            NinthBeam.shine(pose, type -> buffers.getBuffer(ThroughWalls.BEAM), partial, time, tall);
        } else {
            NinthBeam.shine(pose, buffers, partial, time, (int) (TALL * left * left));
        }
        pose.popPose();
    }

    private double deep(Reflection reflection) {
        Vec3 eye = entityRenderDispatcher.camera.getPosition();
        Vec3 to = eye.subtract(reflection.position()).multiply(1, 0, 1);
        double out = 0;
        while (out < to.length() && reflection.level().getFluidState(BlockPos.containing(reflection.position().add(to.normalize().scale(out + STEP)))).is(FluidTags.WATER)) {
            out += STEP;
        }
        return (eye.y - reflection.getY()) * out / Math.max(STEP, to.length() - out);
    }
}
