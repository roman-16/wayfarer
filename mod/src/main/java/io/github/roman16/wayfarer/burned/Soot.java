package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Works;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;

public final class Soot {
    private static final double PATCHES = 0.16;
    private static final double STREAKS = 0.35;

    private Soot() {}

    static double noise(BlockPos at, double scale) {
        double x = at.getX() * scale;
        double y = at.getY() * scale;
        double z = at.getZ() * scale;
        return (Math.sin(x + Math.sin(z * 0.7) * 1.3) + Math.sin(z * 1.1 + y * 0.9) + Math.sin((x - z) * 0.6 + y * 1.3 + 2)) / 3;
    }

    private static double speckle(BlockPos at, double strong) {
        return (Works.mix(at, 10) - 5) * strong;
    }

    public static Block stone(BlockPos at, int up) {
        double soot = noise(at, STREAKS) + up * 0.045 + speckle(at, 0.03);
        if (soot > 0.75) {
            return Works.mix(at, 5) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
        }
        if (soot > 0.35) {
            return Works.mix(at, 4) == 0 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS;
        }
        if (soot > 0.05) {
            return Works.mix(at, 4) == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF_BRICKS;
        }
        return switch (Works.mix(at, 7)) {
            case 0 -> Blocks.CRACKED_STONE_BRICKS;
            case 1 -> Blocks.COBBLESTONE;
            case 2 -> Blocks.ANDESITE;
            default -> Blocks.STONE_BRICKS;
        };
    }

    static Block ground(BlockPos at) {
        double soot = noise(at, PATCHES) + speckle(at, 0.05);
        return soot > 0.55 ? Blocks.BLACK_CONCRETE_POWDER : soot > 0.2 ? Blocks.GRAY_CONCRETE_POWDER : soot > -0.1 || Works.mix(at, 3) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
    }

    static boolean blooms(BlockPos at) {
        return noise(at.above(40), 0.22) > 0.05 && Works.mix(at.above(2), 100) < 42;
    }

    static Block slab(Block stone) {
        if (stone == Blocks.STONE_BRICKS || stone == Blocks.CRACKED_STONE_BRICKS) {
            return Blocks.STONE_BRICK_SLAB;
        }
        if (stone == Blocks.DEEPSLATE_BRICKS || stone == Blocks.CRACKED_DEEPSLATE_BRICKS) {
            return Blocks.DEEPSLATE_BRICK_SLAB;
        }
        if (stone == Blocks.POLISHED_BLACKSTONE_BRICKS || stone == Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) {
            return Blocks.POLISHED_BLACKSTONE_BRICK_SLAB;
        }
        return stone == Blocks.TUFF_BRICKS ? Blocks.TUFF_BRICK_SLAB : Blocks.COBBLESTONE_SLAB;
    }

    static Block step(Block stone) {
        if (stone == Blocks.DEEPSLATE_BRICKS || stone == Blocks.CRACKED_DEEPSLATE_BRICKS) {
            return Blocks.DEEPSLATE_BRICK_STAIRS;
        }
        if (stone == Blocks.POLISHED_BLACKSTONE_BRICKS || stone == Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS) {
            return Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS;
        }
        return stone == Blocks.TUFF_BRICKS ? Blocks.TUFF_BRICK_STAIRS : stone == Blocks.COBBLESTONE ? Blocks.COBBLESTONE_STAIRS : Blocks.STONE_BRICK_STAIRS;
    }

    static BlockState under(Block stairs, Direction up) {
        return Sketch.stairs(stairs, up).setValue(BlockStateProperties.HALF, Half.TOP);
    }

    static BlockState beam(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }
}
