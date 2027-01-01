package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

final class Meadow {
    private static final double TRUNK = 1.6;
    private static final int CLEARED = 16;
    private static final int CROWN = 5;
    private static final int FENCE = 15;
    private static final int MOWN = 7;
    private static final int TREE = 9;

    private Meadow() {}

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ());
        Direction side = station.facing().getClockWise();
        int radius = Balance.get().meadow().radius();
        Works.clear(level, middle.above(), CLEARED, Holes.TALL);
        mow(level, middle, radius + MOWN);
        fence(level, middle, station.facing());
        tree(level, middle, middle.relative(side, radius + 1));
        Holes.cut(level, middle);
        BlockPos stone = middle.relative(side, -radius - 1);
        Works.set(level, Land.ground(level, stone.getX(), stone.getZ()).above(), Things.HALF_STONE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, side));
        return middle;
    }

    private static void mow(ServerLevel level, BlockPos middle, int reach) {
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                BlockPos ground = Land.ground(level, middle.getX() + dx, middle.getZ() + dz);
                if (Math.hypot(dx, dz) > reach + Works.mix(ground, 3)) {
                    continue;
                }
                for (int up = 2; up >= 1; up--) {
                    BlockState plant = level.getBlockState(ground.above(up));
                    if (!plant.isAir() && plant.getFluidState().isEmpty() && plant.getCollisionShape(level, ground.above(up)).isEmpty()) {
                        Works.set(level, ground.above(up), Blocks.AIR);
                    }
                }
            }
        }
    }

    private static void tree(ServerLevel level, BlockPos middle, BlockPos near) {
        BlockPos foot = Land.ground(level, near.getX(), near.getZ()).above();
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -CROWN; dx <= CROWN; dx++) {
            for (int dz = -CROWN; dz <= CROWN; dz++) {
                for (int up = -1; up <= TREE + CROWN; up++) {
                    BlockPos at = foot.offset(dx, up, dz);
                    double out = Math.hypot(dx, dz);
                    double crown = Math.sqrt(dx * dx + dz * dz + Math.pow((up - TREE) * 1.35, 2)) + Works.mix(at, 3) * 0.35;
                    if (Holes.gone(middle, at)) {
                        continue;
                    }
                    if (up <= TREE && out < (up < 1 ? TRUNK + 0.6 : TRUNK - up * 0.05)) {
                        Works.set(level, at, Blocks.OAK_WOOD);
                    } else if (crown < CROWN && level.getBlockState(at).canBeReplaced()) {
                        Works.set(level, at, leaves);
                    }
                }
            }
        }
        Direction branch = Direction.getNearest(near.getX() - middle.getX(), 0, near.getZ() - middle.getZ()).getClockWise();
        for (int out = 1; out <= 3; out++) {
            Works.set(level, foot.above(TREE - 3 + out / 2).relative(branch, out + 1), Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, branch.getAxis()));
        }
    }

    private static void fence(ServerLevel level, BlockPos middle, Direction along) {
        for (int step = -FENCE; step <= FENCE; step++) {
            BlockPos at = middle.relative(along, step).relative(along.getClockWise(), 2);
            if (Holes.gone(middle, at) || Works.mix(at, 9) == 0) {
                continue;
            }
            BlockPos foot = Land.ground(level, at.getX(), at.getZ()).above();
            Works.join(level, foot, Blocks.OAK_FENCE.defaultBlockState());
        }
        for (int step = -FENCE; step <= FENCE; step++) {
            BlockPos at = middle.relative(along, step).relative(along.getClockWise(), 2);
            BlockPos foot = Land.ground(level, at.getX(), at.getZ());
            if (level.getBlockState(foot).is(Blocks.OAK_FENCE)) {
                Works.join(level, foot, Blocks.OAK_FENCE.defaultBlockState());
            }
        }
    }
}
