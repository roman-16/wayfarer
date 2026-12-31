package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

final class Bridge {
    private static final double BEND = 2.5;
    private static final double BEND_LENGTH = 11;
    private static final int BANK_RISE = 3;
    private static final int CUT_HALF = 4;
    private static final int CUT_REACH = 48;
    private static final int LEAST_REACH = 12;
    private static final int LONGEST = 24;
    private static final int LONG = 14;
    private static final int ONTO_LAND = 2;
    private static final int PATH = 6;
    private static final int RISE_HALVES = 4;
    private static final int SIDE = 2;
    private static final int SIGNAL_ASIDE = 5;
    private static final int SIGNAL_BACK = 4;
    private static final int SIGNAL_CLEAR = 3;
    private static final int SMOKE = 32;
    private static final int TALL = 20;

    private Bridge() {}

    static boolean fits(ServerLevel level, Trip.Station station) {
        Direction along = station.facing();
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ());
        if (!level.getFluidState(middle).isEmpty()) {
            int before = shore(level, middle, along.getOpposite());
            int after = shore(level, middle, along);
            return before < LONGEST && after < LONGEST && Math.abs(top(level, middle, along, -before) - top(level, middle, along, after)) <= BANK_RISE;
        }
        return IntStream.rangeClosed(-LEAST_REACH, LEAST_REACH).allMatch(reach -> open(level, middle, along, reach));
    }

    private static int top(ServerLevel level, BlockPos middle, Direction along, int step) {
        BlockPos at = middle.relative(along, step);
        return Land.ground(level, at.getX(), at.getZ()).getY();
    }

    static BlockPos creek(ServerLevel level, Trip.Station station) {
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ());
        if (!level.getFluidState(middle).isEmpty()) {
            return middle;
        }
        cut(level, middle, station.facing(), station.facing().getClockWise());
        return middle.below();
    }

    static void raise(ServerLevel level, Trip.Station station) {
        Direction along = station.facing();
        Direction side = along.getClockWise();
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ());
        if (level.getFluidState(middle).isEmpty()) {
            cut(level, middle, along, side);
        }
        int before = shore(level, middle, along.getOpposite());
        int after = shore(level, middle, along);
        int first = -before - ONTO_LAND;
        int last = after + ONTO_LAND;
        int base = IntStream.of(first, -before, after, last).map(step -> top(level, middle, along, step)).max().orElseThrow();
        int length = last - first;
        int top = 0;
        for (int step = first; step <= last; step++) {
            int halves = (int) Math.round(RISE_HALVES * Math.sin(Math.PI * (step - first) / length));
            BlockPos deck = middle.relative(along, step).atY(base + halves / 2);
            boolean pier = length > LONG && (step == first + length / 3 || step == last - length / 3);
            row(level, deck, side, halves % 2 == 1, pier, step == first || step == last);
            if (step == (first + last) / 2) {
                top = deck.getY() + 1;
            }
        }
        for (Direction way : new Direction[] {along, along.getOpposite()}) {
            BlockPos end = middle.relative(along, way == along ? last : first).atY(base);
            Works.ease(level, end, way, SIDE);
            path(level, end, way, side);
        }
        signal(level, middle.relative(along, first - SIGNAL_BACK).relative(side, SIGNAL_ASIDE));
        BlockPos home = middle.relative(along, (first + last) / 2).atY(top);
        Works.spawn(level, Things.KNIGHT.get(), Vec3.atBottomCenterOf(home), along.getOpposite().toYRot(), knight -> knight.guard(home, along.getOpposite()));
    }

    private static void signal(ServerLevel level, BlockPos near) {
        BlockPos ground = Land.ground(level, near.getX(), near.getZ());
        Works.clear(level, ground.above(), SIGNAL_CLEAR, SMOKE);
        Works.set(level, ground, Blocks.HAY_BLOCK);
        level.setBlockAndUpdate(ground.above(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
    }

    private static int shore(ServerLevel level, BlockPos middle, Direction way) {
        for (int step = 1; step < LONGEST; step++) {
            BlockPos at = middle.relative(way, step);
            if (level.getFluidState(Land.ground(level, at.getX(), at.getZ())).isEmpty()) {
                return step;
            }
        }
        return LONGEST;
    }

    private static BlockState stone(BlockPos at) {
        int mix = Works.mix(at, 11);
        Block block = mix < 2 ? Blocks.MOSSY_STONE_BRICKS : mix == 5 ? Blocks.CRACKED_STONE_BRICKS : mix == 8 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS;
        return block.defaultBlockState();
    }

    private static void row(ServerLevel level, BlockPos deck, Direction side, boolean half, boolean pier, boolean end) {
        for (int across = -SIDE; across <= SIDE; across++) {
            BlockPos at = deck.relative(side, across);
            boolean rail = Math.abs(across) == SIDE;
            for (int above = 1; above <= TALL; above++) {
                if (Works.hollow(level.getBlockState(at.above(above)))) {
                    Works.set(level, at.above(above), Blocks.AIR);
                }
            }
            Works.set(level, at, stone(at));
            if (Works.hollow(level.getBlockState(at.below()))) {
                Works.set(level, at.below(), stone(at.below()));
            }
            if (pier && !rail) {
                Works.foot(level, at.below(), Blocks.STONE_BRICKS.defaultBlockState());
            }
            if (end) {
                Works.foot(level, at, Blocks.COBBLESTONE.defaultBlockState());
            }
            if (rail) {
                BlockPos wall = half ? at.above(2) : at.above();
                if (half) {
                    Works.set(level, at.above(), stone(at.above()));
                }
                if (end) {
                    Works.set(level, wall, Blocks.CHISELED_STONE_BRICKS);
                    level.setBlockAndUpdate(wall.above(), Blocks.LANTERN.defaultBlockState());
                } else {
                    Works.join(level, wall, (Works.mix(at, 5) == 0 ? Blocks.MOSSY_STONE_BRICK_WALL : Blocks.STONE_BRICK_WALL).defaultBlockState());
                }
            } else if (half) {
                Works.set(level, at.above(), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
    }

    private static void path(ServerLevel level, BlockPos from, Direction way, Direction side) {
        for (int step = 1; step <= PATH; step++) {
            for (int across = -1; across <= 1; across++) {
                BlockPos at = from.relative(way, step).relative(side, across);
                BlockPos ground = Land.ground(level, at.getX(), at.getZ());
                if (level.getFluidState(ground).isEmpty() && Works.mix(ground, 6) > step / 2) {
                    Works.set(level, ground, Works.mix(ground.above(), 3) == 0 ? Blocks.COARSE_DIRT : Blocks.GRAVEL);
                }
            }
        }
    }

    private static void cut(ServerLevel level, BlockPos middle, Direction along, Direction side) {
        int water = middle.getY() - 1;
        for (int sign : new int[] {1, -1}) {
            for (int reach = sign == 1 ? 0 : 1; reach <= CUT_REACH; reach++) {
                double bend = bend(reach * sign);
                int half = CUT_HALF - (reach > CUT_REACH * 3 / 4 ? 1 : 0);
                if (!open(level, middle, along, reach * sign) || !open(level, middle, along, (reach + 1) * sign)) {
                    break;
                }
                for (int across = -half; across <= half; across++) {
                    BlockPos column = middle.relative(side, reach * sign).relative(along, (int) Math.round(bend) + across);
                    boolean bank = Math.abs(across) == half;
                    int top = Land.ground(level, column.getX(), column.getZ()).getY();
                    for (int y = water + 1; y <= top + 1 && !bank; y++) {
                        Works.set(level, column.atY(y), Blocks.AIR);
                    }
                    Works.clear(level, column.atY(water + 1), 0, TALL);
                    int mix = Works.mix(column, 5);
                    if (bank && mix > 1) {
                        Works.set(level, column.atY(top), mix == 2 ? Blocks.COARSE_DIRT : Blocks.GRAVEL);
                    } else if (!bank) {
                        level.setBlock(column.atY(water), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                        boolean deep = Math.abs(across) < half - 1;
                        if (deep) {
                            level.setBlock(column.atY(water - 1), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                        }
                        Works.set(level, column.atY(water - (deep ? 2 : 1)), mix == 0 ? Blocks.COBBLESTONE : Blocks.GRAVEL);
                    }
                }
            }
        }
    }

    private static double bend(int reach) {
        return Math.sin(reach / BEND_LENGTH) * BEND;
    }

    private static boolean open(ServerLevel level, BlockPos middle, Direction along, int reach) {
        int water = middle.getY() - 1;
        BlockPos line = middle.relative(along.getClockWise(), reach).relative(along, (int) Math.round(bend(reach)));
        return IntStream.rangeClosed(-CUT_HALF - 1, CUT_HALF + 1).map(across -> top(level, line, along, across)).allMatch(top -> top >= water && top <= water + BANK_RISE);
    }
}
