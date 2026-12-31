package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

final class Chains {
    static final ResourceLocation LINKS = ResourceLocation.withDefaultNamespace("textures/block/chain.png");
    private static final double SAGS = 0.05;
    private static final float HALF = 1.5f / 16;
    private static final int PIECES = 12;

    private Chains() {}

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v, int light) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    private static Vec3 point(Vec3 from, Vec3 to, double share, double slack) {
        return from.lerp(to, share).subtract(0, slack * 4 * share * (1 - share), 0);
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture, Vec3 from, Vec3 to, int light) {
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        double length = to.subtract(from).length();
        double slack = length * SAGS;
        Vec3 way = to.subtract(from).normalize();
        Vec3 side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(way).normalize();
        float v = 0;
        for (int piece = 0; piece < PIECES; piece++) {
            Vec3 start = point(from, to, piece / (double) PIECES, slack);
            Vec3 end = point(from, to, (piece + 1) / (double) PIECES, slack);
            float next = v + (float) (end.subtract(start).length());
            quad(buffer, pose.last(), start, end, side, 0, v, next, light);
            quad(buffer, pose.last(), start, end, up, 3f / 16, v, next, light);
            v = next % 1;
        }
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, Vec3 start, Vec3 end, Vec3 across, float u, float v, float next, int light) {
        Vec3 off = across.scale(HALF);
        corner(buffer, pose, start.subtract(off), u, v, light);
        corner(buffer, pose, start.add(off), u + 3f / 16, v, light);
        corner(buffer, pose, end.add(off), u + 3f / 16, next, light);
        corner(buffer, pose, end.subtract(off), u, next, light);
    }
}
