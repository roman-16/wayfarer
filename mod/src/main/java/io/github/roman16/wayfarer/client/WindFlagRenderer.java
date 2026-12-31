package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.mountain.WindFlagBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class WindFlagRenderer implements BlockEntityRenderer<WindFlagBlock.Cloth> {
    private static final double HANGS = Math.toRadians(76);
    private static final double STREAMS = Math.toRadians(6);
    private static final float HIGH = 1.1f;
    private static final float LONG = 1.9f;
    private static final float TOP = 0.95f;
    private static final int PIECES = 8;
    private static final int SEEN_BLOCKS = 96;

    WindFlagRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public int getViewDistance() {
        return SEEN_BLOCKS;
    }

    @Override
    public AABB getRenderBoundingBox(WindFlagBlock.Cloth cloth) {
        return new AABB(cloth.getBlockPos()).inflate(LONG);
    }

    @Override
    public void render(WindFlagBlock.Cloth cloth, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = cloth.getLevel();
        if (level == null) {
            return;
        }
        BlockPos at = cloth.getBlockPos();
        double strong = Winds.strength(level, partial);
        Vec3 wind = Winds.towards(level, at);
        double time = (level.getGameTime() % 24000 + partial) * (0.12 + strong * 0.75) + at.hashCode() % 64;
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(Wayfarer.id("textures/entity/wind_flag_" + cloth.getBlockState().getValue(WindFlagBlock.CLOTH) + ".png")));
        Vec3 side = new Vec3(-wind.z, 0, wind.x);
        Vec3 from = new Vec3(0.5, TOP, 0.5);
        double droop = Mth.lerp(strong, HANGS, STREAMS);
        for (int piece = 0; piece < PIECES; piece++) {
            double wave = Math.sin(time - piece * 0.85);
            double angle = droop * (piece == 0 ? 0.6 : 1) + wave * (0.05 + strong * 0.22);
            Vec3 to = from.add(wind.scale(Math.cos(angle) * LONG / PIECES)).add(0, -Math.sin(angle) * LONG / PIECES, 0).add(side.scale(wave * strong * 0.05));
            quad(pose.last(), buffer, from, to, piece / (float) PIECES, (piece + 1) / (float) PIECES, side, light);
            from = to;
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, float u, float next, Vec3 normal, int light) {
        corner(pose, buffer, from, 0, u, 0, normal, light);
        corner(pose, buffer, from, -HIGH, u, 1, normal, light);
        corner(pose, buffer, to, -HIGH, next, 1, normal, light);
        corner(pose, buffer, to, 0, next, 0, normal, light);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float up, float u, float v, Vec3 normal, int light) {
        buffer.addVertex(pose, (float) at.x, (float) at.y + up, (float) at.z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) normal.x, 0.4f, (float) normal.z);
    }
}
