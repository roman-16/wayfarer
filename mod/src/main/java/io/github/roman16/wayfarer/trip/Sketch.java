package io.github.roman16.wayfarer.trip;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public final class Sketch {
    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final Deque<BlockPos> joins = new ArrayDeque<>();

    public record Frame(BlockPos origin, Direction front) {
        public BlockPos at(int right, int up, int out) {
            return origin.relative(front.getClockWise(), right).above(up).relative(front, out);
        }

        public Direction right() {
            return front.getClockWise();
        }

        public Direction left() {
            return front.getCounterClockWise();
        }

        public Direction back() {
            return front.getOpposite();
        }
    }

    public void set(BlockPos at, BlockState state) {
        BlockPos key = at.immutable();
        blocks.remove(key);
        blocks.put(key, state);
    }

    public void set(BlockPos at, Block block) {
        set(at, block.defaultBlockState());
    }

    public BlockState planned(BlockPos at) {
        return blocks.getOrDefault(at, Blocks.VOID_AIR.defaultBlockState());
    }

    public Map<BlockPos, BlockState> blocks() {
        return blocks;
    }

    public void bed(BlockPos foot, Direction head, Block bed) {
        BlockState state = bed.defaultBlockState().setValue(BedBlock.FACING, head);
        set(foot, state.setValue(BedBlock.PART, BedPart.FOOT));
        set(foot.relative(head), state.setValue(BedBlock.PART, BedPart.HEAD));
    }

    public void door(BlockPos at, Direction out, Block door) {
        BlockState state = door.defaultBlockState().setValue(DoorBlock.FACING, out.getOpposite());
        set(at, state);
        set(at.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    public static BlockState stairs(Block block, Direction up) {
        return block.defaultBlockState().setValue(StairBlock.FACING, up);
    }

    private static boolean joins(BlockState state) {
        return state.getBlock() instanceof FenceBlock || state.getBlock() instanceof WallBlock || state.getBlock() instanceof IronBarsBlock || state.getBlock() instanceof StairBlock;
    }

    public boolean raise(ServerLevel level, int most) {
        for (int each = 0; each < most && !blocks.isEmpty(); each++) {
            Map.Entry<BlockPos, BlockState> next = blocks.entrySet().iterator().next();
            blocks.remove(next.getKey());
            level.setBlock(next.getKey(), next.getValue(), Works.FLAGS);
            if (joins(next.getValue())) {
                joins.add(next.getKey());
            }
        }
        if (!blocks.isEmpty()) {
            return false;
        }
        join(level, joins);
        joins.clear();
        return true;
    }

    public static void join(ServerLevel level, Collection<BlockPos> laid) {
        for (BlockPos at : laid) {
            BlockState state = level.getBlockState(at);
            BlockState joined = joins(state) ? Block.updateFromNeighbourShapes(state, level, at) : state;
            if (joined != state) {
                level.setBlock(at, joined, Works.FLAGS);
            }
        }
    }
}
