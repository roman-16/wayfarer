package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.dragon.Scorch;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.model.data.ModelData;

final class ScorchRenderer extends EntityRenderer<Scorch> {
    private static final float GROW_TICKS = 8;
    private static final int FLAMES = 16;
    private static final int LIFT = 3;

    private final BlockRenderDispatcher blocks;

    ScorchRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(Scorch scorch, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = scorch.tickCount + partial;
        float size = Math.min(Mth.clamp(age / GROW_TICKS, 0, 1), Mth.clamp((Scorch.lasts() - age) / GROW_TICKS, 0, 1));
        RandomSource random = RandomSource.create(scorch.getId());
        for (int flame = 0; flame < FLAMES; flame++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double out = Math.sqrt(random.nextDouble()) * Scorch.radius();
            double x = Math.cos(angle) * out;
            double z = Math.sin(angle) * out;
            float each = size * (0.7f + random.nextFloat() * 0.6f);
            BlockPos at = BlockPos.containing(scorch.getX() + x, scorch.getY(), scorch.getZ() + z);
            double ground = scorch.level().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) - scorch.getY();
            if (Math.abs(ground) > LIFT) {
                continue;
            }
            pose.pushPose();
            pose.translate(x - each / 2, ground, z - each / 2);
            pose.scale(each, each, each);
            blocks.renderSingleBlock(Blocks.FIRE.defaultBlockState(), pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY, RenderType.cutout());
            pose.popPose();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Scorch scorch) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
