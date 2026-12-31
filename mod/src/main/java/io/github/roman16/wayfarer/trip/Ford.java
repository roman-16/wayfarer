package io.github.roman16.wayfarer.trip;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Ford {
    private static final double POOL = 4.4;
    private static final double RISES = 0.4;
    private static final double SHELF = 1.4;
    private static final int BANK = 14;
    private static final int CHAIN = 4;
    private static final int DEEP = 2;
    private static final int LOW = 8;
    private static final int POST = 7;
    private static final int TALL = 20;

    private Ford() {}

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        Direction along = station.facing();
        Direction side = along.getClockWise();
        BlockPos surface = Bridge.creek(level, station);
        for (int dx = -BANK; dx <= BANK; dx++) {
            for (int dz = -BANK; dz <= BANK; dz++) {
                double out = Math.hypot(dx, dz) + Works.mix(surface.offset(dx, 0, dz), 3) * 0.2;
                BlockPos column = surface.offset(dx, 0, dz);
                if (out <= POOL) {
                    pool(level, column, DEEP);
                } else if (out <= POOL + SHELF) {
                    pool(level, column, 1);
                } else if (out <= BANK) {
                    bank(level, column, surface.getY() + (int) ((out - POOL - SHELF) * RISES));
                }
            }
        }
        throne(level, surface.relative(side, 3), side.getOpposite());
        ferry(level, surface, along, side);
        return surface.below(DEEP - 1);
    }

    private static void clear(ServerLevel level, BlockPos top) {
        for (int up = TALL; up >= 1; up--) {
            BlockPos at = top.above(up);
            if (!level.isEmptyBlock(at) && (up < LOW || Works.hollow(level.getBlockState(at)))) {
                Works.set(level, at, Blocks.AIR);
            }
        }
    }

    private static void pool(ServerLevel level, BlockPos column, int deep) {
        clear(level, column);
        for (int down = 0; down < deep; down++) {
            level.setBlock(column.below(down), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        }
        int mix = Works.mix(column, 6);
        for (int down = deep; down <= DEEP + 1; down++) {
            Works.set(level, column.below(down), mix == 0 ? Blocks.MOSSY_COBBLESTONE : mix == 1 ? Blocks.CLAY : Blocks.GRAVEL);
        }
    }

    private static void bank(ServerLevel level, BlockPos column, int most) {
        BlockPos ground = Land.ground(level, column.getX(), column.getZ());
        if (!level.getFluidState(ground).isEmpty()) {
            return;
        }
        BlockPos top = ground.atY(Mth.clamp(ground.getY(), column.getY(), most));
        BlockState skin = level.getBlockState(ground);
        if (top.getY() < ground.getY()) {
            clear(level, top);
            Works.set(level, top, skin);
        } else if (top.getY() > ground.getY()) {
            for (int y = ground.getY(); y < top.getY(); y++) {
                Works.set(level, ground.atY(y), Blocks.DIRT);
            }
            Works.set(level, top, skin);
        }
    }

    private static BlockState wet(BlockState state) {
        return state.setValue(BlockStateProperties.WATERLOGGED, true);
    }

    private static void throne(ServerLevel level, BlockPos surface, Direction looks) {
        BlockPos seat = surface.below(DEEP - 1);
        Works.set(level, seat, wet(Blocks.MOSSY_STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, looks.getOpposite())));
        BlockPos back = seat.relative(looks.getOpposite());
        Works.set(level, back, Blocks.CHISELED_STONE_BRICKS);
        Works.set(level, back.above(), Blocks.MOSSY_STONE_BRICKS);
        Works.set(level, back.above(2), Blocks.STONE_BRICK_SLAB);
        for (Direction arm : new Direction[] {looks.getClockWise(), looks.getCounterClockWise()}) {
            Works.join(level, seat.relative(arm), wet(Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState()));
            Works.set(level, back.relative(arm), Blocks.MOSSY_STONE_BRICKS);
        }
        Works.set(level, seat.relative(looks), wet(Blocks.SOUL_LANTERN.defaultBlockState()));
    }

    private static void ferry(ServerLevel level, BlockPos surface, Direction along, Direction side) {
        for (int sign = -1; sign <= 1; sign += 2) {
            Direction way = sign > 0 ? along : along.getOpposite();
            BlockPos bank = surface.relative(way, POST).relative(side, -2);
            BlockPos foot = Land.ground(level, bank.getX(), bank.getZ()).above();
            int top = Math.max(foot.getY() + 2, surface.getY() + 3);
            for (int y = foot.getY(); y <= top; y++) {
                Works.set(level, foot.atY(y), Blocks.STRIPPED_SPRUCE_LOG);
            }
            for (int step = 1; step <= CHAIN - (sign > 0 ? 2 : 0); step++) {
                Works.set(level, foot.atY(top).relative(way.getOpposite(), step), Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, along.getAxis()));
            }
            int hangs = sign > 0 ? 3 : 1;
            for (int down = 1; down <= hangs; down++) {
                BlockPos link = foot.atY(top).relative(way.getOpposite(), CHAIN - (sign > 0 ? 2 : 0)).below(down);
                if (level.isEmptyBlock(link)) {
                    Works.set(level, link, Blocks.CHAIN);
                }
            }
        }
        BlockPos raft = surface.relative(along, -4).relative(side, -5);
        for (int across = -1; across <= 1; across++) {
            for (int out = -1; out <= 2; out++) {
                BlockPos ground = Land.ground(level, raft.relative(side, across).relative(along, out).getX(), raft.relative(side, across).relative(along, out).getZ());
                boolean water = !level.getFluidState(ground).isEmpty();
                BlockState plank = (across == 0 ? Blocks.DARK_OAK_SLAB : Blocks.SPRUCE_SLAB).defaultBlockState();
                if (Works.mix(ground, 5) > 0) {
                    Works.set(level, water ? ground : ground.above(), water ? wet(plank.setValue(SlabBlock.TYPE, SlabType.TOP)) : plank);
                }
            }
        }
    }
}
