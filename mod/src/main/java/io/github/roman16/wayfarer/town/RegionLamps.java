package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class RegionLamps extends Feature<NoneFeatureConfiguration> {
    private static final int CHUNK = 16;
    private static final int HIGHEST = 7;
    private static final int LOWEST = 2;
    private static final int TRIES = 12;

    RegionLamps() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        Optional<Town.Site> site = Town.built();
        if (site.isEmpty()) {
            return false;
        }
        Balance.Town balance = Balance.get().town();
        double away = Math.sqrt(context.origin().distSqr(site.get().middle().atY(context.origin().getY())));
        double chance = Mth.lerp(away / balance.regionBlocks(), balance.treeLampsNear(), balance.treeLampsFar());
        if (away > balance.regionBlocks() || context.random().nextDouble() > chance) {
            return false;
        }
        for (int each = 0; each < TRIES; each++) {
            int x = context.origin().getX() + context.random().nextInt(CHUNK);
            int z = context.origin().getZ() + context.random().nextInt(CHUNK);
            if (hang(context.level(), site.get(), x, z)) {
                return true;
            }
        }
        return false;
    }

    static boolean hang(WorldGenLevel level, Town.Site site, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        while (at.getY() > level.getMinBuildHeight() && !ground(level, at)) {
            at.move(Direction.DOWN);
        }
        BlockPos ground = at.immutable();
        for (int up = LOWEST; up <= HIGHEST + 1; up++) {
            BlockPos bough = ground.above(up + 1);
            boolean leaves = level.getBlockState(bough).is(BlockTags.LEAVES) || level.getBlockState(bough).is(BlockTags.LOGS);
            if (leaves && level.isEmptyBlock(ground.above(up)) && level.isEmptyBlock(ground.above(up - 1))) {
                level.setBlock(ground.above(up), Blocks.CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(ground.above(up - 1), Things.DIGGERS_LAMP.get().defaultBlockState().setValue(LanternBlock.HANGING, true)
                        .setValue(DiggersLampBlock.LIGHT, Town.hung(site, ground.above(up - 1))), Block.UPDATE_CLIENTS);
                return true;
            }
        }
        return false;
    }

    private static boolean ground(WorldGenLevel level, BlockPos at) {
        return level.getBlockState(at).isFaceSturdy(level, at, Direction.UP) && !level.getBlockState(at).is(BlockTags.LEAVES) && !level.getBlockState(at).is(BlockTags.LOGS);
    }
}
