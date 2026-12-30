package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.desert.Hearing;
import io.github.roman16.wayfarer.desert.SandWorm;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

final class SandWormRenderer extends EntityRenderer<SandWorm> {
    private static final ResourceLocation BODY = Wayfarer.id("textures/entity/worm_body.png");
    private static final ResourceLocation GLOW = Wayfarer.id("textures/entity/worm_glow.png");
    private static final ResourceLocation HEAD = Wayfarer.id("textures/entity/worm_head.png");
    private static final double DEEPEST_MOUND = -9.5;
    private static final double GLOWS_FROM = 9;
    private static final double GLOWS_TO = 16;
    private static final double HOLLOW_BLOCKS = 2;
    private static final double HOLLOW_SHARE = 0.15;
    private static final double MOUND_BLOCKS = 6.5;
    private static final double MOUND_HIGH = 2.1;
    private static final double MOUND_LONG = 40;
    private static final float BLOCK = 2;
    private static final float HEAD_SCALE = 1.9f;
    private static final int BRIGHT = 0xF000F0;
    private static final int NECK = 5;
    private static final int PIECE = 4;
    private static final int SHEET = 256;

    private final ModelPart body;
    private final ModelPart lower;
    private final ModelPart upper;

    SandWormRenderer(EntityRendererProvider.Context context) {
        super(context);
        MeshDefinition ring = new MeshDefinition();
        ring.getRoot().addOrReplaceChild("wide", CubeListBuilder.create().texOffs(0, 0).addBox(-32, -20, -18, 64, 40, 36), PartPose.ZERO);
        ring.getRoot().addOrReplaceChild("tall", CubeListBuilder.create().texOffs(0, 80).addBox(-22, -28, -17, 44, 56, 34), PartPose.ZERO);
        body = LayerDefinition.create(ring, SHEET, SHEET).bakeRoot();
        MeshDefinition head = new MeshDefinition();
        PartDefinition top = head.getRoot().addOrReplaceChild("upper", CubeListBuilder.create().texOffs(0, 0).addBox(-34, 0, 0, 68, 26, 60), PartPose.ZERO);
        top.addOrReplaceChild("brow", CubeListBuilder.create().texOffs(0, 88).addBox(-24, 24, -10, 48, 8, 54), PartPose.ZERO);
        top.addOrReplaceChild("baleen", CubeListBuilder.create().texOffs(0, 236).addBox(-30, -14, 56, 60, 14, 0).texOffs(0, 236).addBox(-30, -14, 44, 60, 14, 0).texOffs(0, 236).addBox(-30, -14, 32, 60, 14, 0), PartPose.ZERO);
        head.getRoot().addOrReplaceChild("lower", CubeListBuilder.create().texOffs(0, 152).addBox(-30, -20, 0, 60, 20, 58), PartPose.ZERO);
        ModelPart whole = LayerDefinition.create(head, SHEET, SHEET).bakeRoot();
        lower = whole.getChild("lower");
        upper = whole.getChild("upper");
    }

    @Override
    public boolean shouldRender(SandWorm worm, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(SandWorm worm) {
        return BODY;
    }

    @Override
    public void render(SandWorm worm, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        double time = worm.tickCount + partial;
        Vec3 here = new Vec3(Mth.lerp(partial, worm.xo, worm.getX()), Mth.lerp(partial, worm.yo, worm.getY()), Mth.lerp(partial, worm.zo, worm.getZ()));
        List<Vec3> spine = worm.spine(partial).stream().map(point -> point.subtract(here)).toList();
        for (double along = NECK + 1; along < SandWorm.LENGTH - 2; along += PIECE) {
            ring(worm, spine, along, time, pose, buffers);
        }
        head(worm, spine, time, pose, buffers);
        if (!worm.sleeps()) {
            mound(worm, here, spine, time, pose, buffers);
        }
    }

    private static void turn(PoseStack pose, Vec3 way) {
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(way.x, way.z)));
        pose.mulPose(Axis.XP.rotation((float) -Math.asin(Mth.clamp(way.y, -1, 1))));
    }

    private static int lit(SandWorm worm, Vec3 near) {
        BlockPos at = BlockPos.containing(worm.position().add(near));
        int top = worm.level().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
        return LevelRenderer.getLightColor(worm.level(), at.atY(Math.max(top, at.getY())));
    }

    private void ring(SandWorm worm, List<Vec3> spine, double along, double time, PoseStack pose, MultiBufferSource buffers) {
        Vec3 before = SandWorm.on(spine, along - PIECE / 2.0);
        Vec3 after = SandWorm.on(spine, along + PIECE / 2.0);
        Vec3 middle = before.add(after).scale(0.5);
        boolean even = (int) (along / PIECE) % 2 == 0;
        double breath = worm.sleeps() ? 0.03 * Math.sin(time * Math.PI / 60 - along / 14) : 0.02 * Math.sin(time / 8 - along / 4);
        float girth = (float) (BLOCK * SandWorm.girth(along) * (even ? 1 : 0.95) * (1 + breath));
        pose.pushPose();
        pose.translate(middle.x, middle.y, middle.z);
        turn(pose, before.subtract(after).normalize());
        pose.scale(girth, girth, BLOCK);
        body.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(BODY)), lit(worm, middle), OverlayTexture.NO_OVERLAY);
        if (!worm.sleeps() && along > GLOWS_FROM && along < GLOWS_TO) {
            pose.scale(1.01f, 1.01f, 1);
            body.render(pose, buffers.getBuffer(RenderType.eyes(GLOW)), BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }

    private void head(SandWorm worm, List<Vec3> spine, double time, PoseStack pose, MultiBufferSource buffers) {
        Vec3 neck = SandWorm.on(spine, NECK);
        pose.pushPose();
        pose.translate(neck.x, neck.y, neck.z);
        turn(pose, SandWorm.on(spine, 1).subtract(neck).normalize());
        pose.scale(HEAD_SCALE, HEAD_SCALE, HEAD_SCALE);
        float open = worm.mouth() + (worm.sleeps() ? 0.05f + 0.04f * (float) Math.sin(time * Math.PI / 60) : 0.02f);
        upper.xRot = -open * 0.5f;
        lower.xRot = open * 0.7f;
        VertexConsumer skin = buffers.getBuffer(RenderType.entityCutoutNoCull(HEAD));
        int light = lit(worm, neck);
        upper.render(pose, skin, light, OverlayTexture.NO_OVERLAY);
        lower.render(pose, skin, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static void mound(SandWorm worm, Vec3 here, List<Vec3> spine, double time, PoseStack pose, MultiBufferSource buffers) {
        Map<BlockPos, Double> lifts = new HashMap<>();
        int reach = Mth.ceil(MOUND_BLOCKS);
        for (double along = 0; along < MOUND_LONG; along += 2) {
            Vec3 point = SandWorm.on(spine, along).add(here);
            int ground = worm.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(point.x), Mth.floor(point.z));
            if (point.y - ground > 1.5 || point.y - ground < DEEPEST_MOUND) {
                continue;
            }
            double high = (MOUND_HIGH - along * MOUND_HIGH / MOUND_LONG) * (1 + 0.1 * Math.sin(time / 3 + along));
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    BlockPos column = new BlockPos(Mth.floor(point.x) + dx, 0, Mth.floor(point.z) + dz);
                    double away = Math.hypot(column.getX() + 0.5 - point.x, column.getZ() + 0.5 - point.z) / (MOUND_BLOCKS * SandWorm.girth(along));
                    if (away < 1) {
                        lifts.merge(column, Math.pow(Math.cos(away * Math.PI / 2), 1.4) * high, Math::max);
                    }
                }
            }
        }
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        lifts.forEach((column, swell) -> {
            double lift = swell * Mth.clamp((Math.hypot(column.getX() + 0.5 - eye.x, column.getZ() + 0.5 - eye.z) - HOLLOW_BLOCKS) / HOLLOW_BLOCKS, HOLLOW_SHARE, 1);
            BlockPos top = column.atY(worm.level().getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()) - 1);
            BlockState ground = worm.level().getBlockState(top);
            if (lift < 0.06 || !ground.is(Hearing.GROUND)) {
                return;
            }
            int light = LevelRenderer.getLightColor(worm.level(), top.above());
            for (double up = lift; up > 0; up--) {
                pose.pushPose();
                pose.translate(top.getX() - here.x, top.getY() + up - here.y, top.getZ() - here.z);
                blocks.renderSingleBlock(ground, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                pose.popPose();
            }
        });
    }
}
