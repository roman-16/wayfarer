package io.github.roman16.wayfarer.coast;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

record House(Verdict verdict, List<BlockPos> beds, Optional<BlockPos> door, Direction out) {
    private static final int MOST = 2048;

    enum Verdict {
        HOLE,
        NO_DOOR,
        STANDS
    }

    private record Way(BlockPos at, Direction out) {}

    private static boolean closes(ServerLevel level, BlockPos at, Direction side) {
        BlockState state = level.getBlockState(at);
        return state.isFaceSturdy(level, at, side) || state.is(BlockTags.STAIRS) || state.is(BlockTags.SLABS) || state.is(BlockTags.IMPERMEABLE) || state.is(BlockTags.LEAVES) || state.getBlock() instanceof IronBarsBlock;
    }

    private static boolean between(ServerLevel level, BlockPos at) {
        return closes(level, at.above(), Direction.DOWN) && closes(level, at.below(), Direction.UP);
    }

    private record Room(boolean closed, Set<BlockPos> cells, Set<BlockPos> beds, Set<Way> doors) {}

    private static Room flood(ServerLevel level, BlockPos from) {
        Set<BlockPos> cells = new HashSet<>(Set.of(from));
        Deque<BlockPos> open = new ArrayDeque<>(cells);
        Set<BlockPos> beds = new HashSet<>();
        Set<Way> doors = new HashSet<>();
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            if (cells.size() > MOST || level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) <= at.getY()) {
                return new Room(false, cells, beds, doors);
            }
            BlockState here = level.getBlockState(at);
            if (here.getBlock() instanceof BedBlock && here.getValue(BedBlock.PART) == BedPart.HEAD) {
                beds.add(at);
            }
            for (Direction way : Direction.values()) {
                BlockPos next = at.relative(way);
                BlockState state = level.getBlockState(next);
                if (state.getBlock() instanceof DoorBlock) {
                    if (way.getAxis().isHorizontal()) {
                        doors.add(new Way(state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? next : next.below(), way));
                    }
                } else if (!(state.getBlock() instanceof FenceGateBlock) && !state.is(BlockTags.TRAPDOORS)) {
                    boolean window = way.getAxis().isHorizontal() && between(level, next) && !between(level, at);
                    if (!closes(level, next, way.getOpposite()) && !window && cells.add(next)) {
                        open.add(next);
                    }
                }
            }
        }
        return new Room(true, cells, beds, doors);
    }

    static House look(ServerLevel level, BlockPos bed) {
        Room first = flood(level, bed);
        if (!first.closed()) {
            return new House(Verdict.HOLE, List.of(), Optional.empty(), Direction.NORTH);
        }
        Set<BlockPos> beds = new HashSet<>(first.beds());
        Set<BlockPos> cells = new HashSet<>(first.cells());
        Set<BlockPos> outside = new HashSet<>();
        Deque<Way> doors = new ArrayDeque<>(first.doors());
        Optional<Way> front = Optional.empty();
        while (!doors.isEmpty()) {
            Way door = doors.poll();
            BlockPos beyond = door.at().relative(door.out());
            if (cells.contains(beyond) || outside.contains(beyond)) {
                continue;
            }
            Room next = flood(level, beyond);
            if (next.closed()) {
                cells.addAll(next.cells());
                beds.addAll(next.beds());
                doors.addAll(next.doors());
            } else {
                outside.add(beyond);
                front = front.or(() -> Optional.of(door));
            }
        }
        return new House(front.isPresent() ? Verdict.STANDS : Verdict.NO_DOOR, beds.stream().sorted().toList(), front.map(Way::at), front.map(Way::out).orElse(Direction.NORTH));
    }
}
