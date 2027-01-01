package io.github.roman16.wayfarer.trip;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

public final class Walkable {
    private static final int DROPS = 3;

    private Walkable() {}

    private static boolean ladder(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).is(Blocks.LADDER);
    }

    private static boolean open(ServerLevel level, BlockPos at) {
        return ladder(level, at) || Stage.free(level, at);
    }

    private static boolean stands(ServerLevel level, BlockPos feet) {
        return open(level, feet) && open(level, feet.above()) && (ladder(level, feet) || !Stage.free(level, feet.below()));
    }

    public static boolean reaches(ServerLevel level, BlockPos from, BlockPos to, int within, double close) {
        return nearest(level, from, to, within).closerThan(to, close);
    }

    public static BlockPos nearest(ServerLevel level, BlockPos from, BlockPos to, int within) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        Deque<BlockPos> next = new ArrayDeque<>(seen);
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            if (ladder(level, at) && open(level, at.above(2)) && seen.add(at.above())) {
                next.add(at.above());
            }
            for (Direction way : Direction.Plane.HORIZONTAL) {
                for (int up = 1; up >= -DROPS; up--) {
                    BlockPos beside = at.relative(way).above(up);
                    boolean clear = up == 1 ? open(level, at.above(2)) : open(level, at.relative(way).above());
                    if (clear && stands(level, beside)) {
                        if (Math.max(Math.abs(beside.getX() - from.getX()), Math.abs(beside.getZ() - from.getZ())) <= within && seen.add(beside)) {
                            next.add(beside);
                        }
                        break;
                    }
                }
            }
        }
        return seen.stream().min(Comparator.comparingDouble(to::distSqr)).orElse(from);
    }
}
