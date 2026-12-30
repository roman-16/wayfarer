package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Things;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class Ground {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int DEEPEST = 3;
    private static final int LEAST_SAND = 2;
    private static final List<TagKey<Block>> NATURAL = List.of(Hearing.GROUND, BlockTags.BASE_STONE_OVERWORLD, BlockTags.DIRT, BlockTags.LEAVES, BlockTags.TERRACOTTA);

    private Ground() {}

    static BlockPos top(LevelAccessor level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
    }

    static boolean built(ServerLevel level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return !state.canBeReplaced() && NATURAL.stream().noneMatch(state::is) && !state.is(Blocks.PACKED_MUD) && !state.is(Blocks.BONE_BLOCK) && !state.is(Blocks.CACTUS);
    }

    static void sift(ServerLevel level, Vec3 at, int radius) {
        BlockPos top = top(level, Mth.floor(at.x), Mth.floor(at.z));
        BlockParticleOption sand = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(top));
        level.sendParticles(sand, at.x, top.getY() + 1.1, at.z, 32, radius / 2.0, 0.1, radius / 2.0, 0.15);
    }

    static void burst(ServerLevel level, Vec3 at, int radius, boolean water) {
        BlockPos top = top(level, Mth.floor(at.x), Mth.floor(at.z));
        BlockState ground = level.getBlockState(top).is(Hearing.GROUND) ? level.getBlockState(top) : Blocks.RED_SAND.defaultBlockState();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, top.getY() + 1.5, at.z, 512, radius / 2.0, 1.5, radius / 2.0, 0.6);
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, ground), at.x, top.getY() + 5, at.z, 128, radius, 4, radius, 0.1);
        level.playSound(null, top, Things.WORM_BURSTS.get(), SoundSource.HOSTILE, 6, 1);
        crater(level, top.getX(), top.getZ(), radius, water);
    }

    static void crater(LevelAccessor level, int x, int z, int radius, boolean water) {
        int reach = radius + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double out = Math.hypot(dx, dz) + (Mth.murmurHash3Mixer((x + dx) * 31 + z + dz) & 3) * 0.2;
                int depth = (int) Math.round(DEEPEST * (1 - out * out / (radius * radius)));
                if (depth > 0) {
                    lower(level, x + dx, z + dz, depth);
                }
            }
        }
        if (water) {
            pool(level, x, z);
        }
    }

    private static void lower(LevelAccessor level, int x, int z, int depth) {
        BlockPos top = top(level, x, z);
        while (level.getBlockState(top).canBeReplaced() && level.getFluidState(top).isEmpty() && top.getY() > level.getMinBuildHeight()) {
            top = top.below();
        }
        if (!level.getBlockState(top).is(Hearing.GROUND)) {
            return;
        }
        BlockState skin = level.getBlockState(top);
        for (int down = 0; down < depth + LEAST_SAND; down++) {
            if (level.getBlockState(top.below(down)).isAir() || !level.getFluidState(top.below(down)).isEmpty()) {
                return;
            }
        }
        for (int down = -1; down < depth; down++) {
            level.setBlock(top.below(down), Blocks.AIR.defaultBlockState(), FLAGS);
        }
        if (!level.getBlockState(top.below(depth)).is(Hearing.GROUND)) {
            level.setBlock(top.below(depth), skin, FLAGS);
        }
    }

    static void pool(LevelAccessor level, int x, int z) {
        BlockPos bottom = top(level, x, z);
        for (BlockPos at : BlockPos.betweenClosed(bottom.offset(-1, 0, -1), bottom.offset(1, 0, 1))) {
            boolean corner = at.getX() != x && at.getZ() != z;
            boolean held = Direction.Plane.HORIZONTAL.stream().allMatch(side -> !level.getBlockState(at.relative(side)).canBeReplaced() || !level.getFluidState(at.relative(side)).isEmpty());
            if (!corner && held && level.getBlockState(at).is(Hearing.GROUND) && level.getBlockState(at.above()).canBeReplaced()) {
                level.setBlock(at, Blocks.WATER.defaultBlockState(), FLAGS);
            }
        }
    }
}
