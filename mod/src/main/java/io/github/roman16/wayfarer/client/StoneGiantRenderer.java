package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.walk.StoneGiant;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

final class StoneGiantRenderer extends EntityRenderer<StoneGiant> {
    private static final float ARM_ASIDE = 2.05f;
    private static final float HIP = 3;
    private static final float LEG_ASIDE = 0.95f;
    private static final float SHOULDER = 6.1f;
    private static final float SINKS = 2.45f;
    private static final int FULL_LIGHT = 0xF000F0;
    private static final List<Stone> TORSO = List.of(
            new Stone(Blocks.MOSSY_STONE_BRICKS, -1.5f, 0, -1), new Stone(Blocks.STONE_BRICKS, -0.5f, 0, -1), new Stone(Blocks.CRACKED_STONE_BRICKS, 0.5f, 0, -1), new Stone(Blocks.STONE_BRICKS, -1.5f, 0, 0), new Stone(Blocks.MOSSY_STONE_BRICKS, -0.5f, 0, 0),
            new Stone(Blocks.STONE_BRICKS, 0.5f, 0, 0), new Stone(Blocks.CRACKED_STONE_BRICKS, -1.5f, 1, -1), new Stone(Blocks.CHISELED_STONE_BRICKS, -0.5f, 1, 0.08f), new Stone(Blocks.MOSSY_STONE_BRICKS, 0.5f, 1, -1), new Stone(Blocks.STONE_BRICKS, -0.5f, 1, -1),
            new Stone(Blocks.MOSSY_STONE_BRICKS, -1.5f, 1, 0), new Stone(Blocks.STONE_BRICKS, 0.5f, 1, 0), new Stone(Blocks.STONE_BRICKS, -1.5f, 2, -1), new Stone(Blocks.MOSSY_COBBLESTONE, -0.5f, 2, -1), new Stone(Blocks.STONE_BRICKS, 0.5f, 2, -1),
            new Stone(Blocks.STONE_BRICKS, -1.5f, 2, 0), new Stone(Blocks.STONE_BRICKS, -0.5f, 2, 0), new Stone(Blocks.CRACKED_STONE_BRICKS, 0.5f, 2, 0), new Stone(Blocks.MOSSY_STONE_BRICKS, -2.2f, 2.35f, -0.6f), new Stone(Blocks.STONE_BRICKS, 1.2f, 2.35f, -0.6f),
            new Stone(Blocks.MOSS_CARPET, -2.2f, 3.35f, -0.6f), new Stone(Blocks.OAK_LOG, -1.6f, 3, -1.1f, 0.6f), new Stone(Blocks.OAK_LOG, -1.6f, 3.6f, -1.1f, 0.6f), new Stone(Blocks.AZALEA_LEAVES, -1.9f, 4.1f, -1.4f, 1.2f), new Stone(Blocks.FLOWERING_AZALEA_LEAVES, -1.1f, 4.5f, -1, 0.8f),
            new Stone(Blocks.FERN, 1.2f, 3.35f, -0.6f));
    private static final List<Stone> HEAD = List.of(new Stone(Blocks.CHISELED_STONE_BRICKS, -0.65f, 0, -0.55f, 1.3f), new Stone(Blocks.MOSSY_STONE_BRICK_SLAB, -0.75f, 1.2f, -0.65f, 1.5f), new Stone(Blocks.STONE_BRICKS, -0.35f, 0.05f, 0.5f, 0.7f));
    private static final List<Stone> EYES = List.of(new Stone(Blocks.SHROOMLIGHT, -0.47f, 0.8f, 0.62f, 0.2f), new Stone(Blocks.SHROOMLIGHT, 0.27f, 0.8f, 0.62f, 0.2f));
    private static final List<Stone> ARM = List.of(new Stone(Blocks.STONE_BRICKS, -0.45f, -1.2f, -0.45f, 0.9f), new Stone(Blocks.MOSSY_STONE_BRICKS, -0.45f, -2.1f, -0.45f, 0.9f), new Stone(Blocks.CRACKED_STONE_BRICKS, -0.45f, -3, -0.45f, 0.9f), new Stone(Blocks.MOSSY_COBBLESTONE, -0.7f, -4.3f, -0.7f, 1.4f));
    private static final List<Stone> LEG = List.of(new Stone(Blocks.STONE_BRICKS, -0.5f, -1, -0.5f), new Stone(Blocks.MOSSY_STONE_BRICKS, -0.5f, -2, -0.5f), new Stone(Blocks.CRACKED_STONE_BRICKS, -0.6f, -3, -0.6f, 1.2f), new Stone(Blocks.COBBLESTONE, -0.45f, -3, 0.3f, 0.9f));

    private final BlockRenderDispatcher blocks;

    StoneGiantRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        shadowRadius = 2.2f;
    }

    private record Stone(BlockState state, float x, float y, float z, float size) {
        Stone(Block block, float x, float y, float z) {
            this(block.defaultBlockState(), x, y, z, 1);
        }

        Stone(Block block, float x, float y, float z, float size) {
            this(block.defaultBlockState(), x, y, z, size);
        }
    }

    private record Bend(float crouched, float armLeft, float armRight, float legLeft, float legRight, float lean) {}

    @Override
    public ResourceLocation getTextureLocation(StoneGiant giant) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    private static float smooth(float share) {
        return (float) Mth.smoothstep(Mth.clamp(share, 0, 1));
    }

    private static Bend bend(StoneGiant giant, float partial) {
        float ticks = giant.stanceTicks(partial);
        StoneGiant.Stance stance = giant.stance();
        float swing = giant.walkAnimation.position(partial) * 0.55f;
        float fast = Math.min(1, giant.walkAnimation.speed(partial) * 2.2f);
        float step = Mth.sin(swing) * fast;
        return switch (stance) {
            case SLEEPS -> new Bend(1, 0, 0, 0, 0, 0);
            case RISES -> new Bend(1 - smooth(ticks / stance.ticks()), 0, 0, 0, 0, 0);
            case LIES_DOWN -> new Bend(smooth(ticks / stance.ticks()), 0, 0, 0, 0, 0);
            case WALKS -> new Bend(0, step * 0.5f, -step * 0.5f, -step * 0.6f, step * 0.6f, 0.06f * fast);
            case SLAMS -> {
                float up = smooth(ticks / (stance.hits() - 6f));
                float down = smooth((ticks - stance.hits() + 5) / 5f);
                float back = smooth((ticks - stance.hits() - 8) / 10f);
                yield new Bend(0, 0.25f * up * (1 - back), -(2.9f * up - 1.9f * down) * (1 - back), 0, 0, (-0.15f * up + 0.55f * down) * (1 - back));
            }
            case STOMPS -> {
                float up = smooth(ticks / (stance.hits() - 4f));
                float down = smooth((ticks - stance.hits() + 3) / 3f);
                yield new Bend(0, 0.4f * up * (1 - down), -0.4f * up * (1 - down), 0, -1.1f * up * (1 - down), -0.1f * up * (1 - down));
            }
        };
    }

    @Override
    public void render(StoneGiant giant, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Bend bend = bend(giant, partial);
        float crouched = bend.crouched();
        float gone = giant.crumbled(partial);
        float breath = Mth.sin((giant.tickCount + partial) * 0.05f) * 0.02f;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, giant.yBodyRotO, giant.yBodyRot)));
        pose.translate(0, -SINKS * crouched - gone * 5, 0);
        for (int side = -1; side <= 1; side += 2) {
            part(pose, buffers, light, LEG, side * (LEG_ASIDE + crouched * 0.35f) + side * gone, HIP, 0, (side < 0 ? bend.legRight() : bend.legLeft()) - 1.45f * crouched, side * 0.3f * crouched, gone * side);
        }
        pose.pushPose();
        pose.translate(0, HIP, 0);
        pose.mulPose(Axis.XP.rotation(bend.lean() + 0.3f * crouched + breath + gone));
        pose.translate(0, -HIP, 0);
        part(pose, buffers, light, TORSO, 0, HIP, 0, 0, 0, gone * 0.6f);
        for (int side = -1; side <= 1; side += 2) {
            part(pose, buffers, light, ARM, side * (ARM_ASIDE + gone), SHOULDER, 0, (side < 0 ? bend.armRight() : bend.armLeft()) - 1.05f * crouched, -side * 0.35f * crouched, side * (0.06f + gone));
        }
        float look = crouched == 0 ? Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partial, giant.yHeadRotO, giant.yHeadRot) - Mth.rotLerp(partial, giant.yBodyRotO, giant.yBodyRot)), -50, 50) : 0;
        pose.pushPose();
        pose.translate(0, HIP + 3, 0.3f);
        pose.mulPose(Axis.YP.rotationDegrees(-look));
        pose.mulPose(Axis.XP.rotation(0.75f * crouched + gone * 2));
        stones(pose, buffers, light, HEAD);
        if (crouched < 0.6f && gone == 0) {
            stones(pose, buffers, FULL_LIGHT, EYES);
        }
        pose.popPose();
        pose.popPose();
        pose.popPose();
        super.render(giant, yaw, partial, pose, buffers, light);
    }

    private void part(PoseStack pose, MultiBufferSource buffers, int light, List<Stone> stones, float x, float y, float z, float pitch, float turn, float roll) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation(turn));
        pose.mulPose(Axis.ZP.rotation(roll));
        pose.mulPose(Axis.XP.rotation(pitch));
        stones(pose, buffers, light, stones);
        pose.popPose();
    }

    private void stones(PoseStack pose, MultiBufferSource buffers, int light, List<Stone> stones) {
        for (Stone stone : stones) {
            pose.pushPose();
            pose.translate(stone.x(), stone.y(), stone.z());
            pose.scale(stone.size(), stone.size(), stone.size());
            blocks.renderSingleBlock(stone.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
    }
}
