package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Wayfarer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class Wild {
    private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, Wayfarer.id("wild_ground"));
    private static final TagKey<Block> GROWN = TagKey.create(Registries.BLOCK, Wayfarer.id("wild_grown"));
    private static final int CROWN_BLOCKS = 5;
    private static final int SPARES_BLOCKS = 8;

    private Wild() {}

    static boolean leaf(BlockState state) {
        return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT);
    }

    private static boolean made(BlockState state) {
        return !state.isAir() && !state.is(GROUND) && !state.is(GROWN);
    }

    public static List<BlockPos> made(ServerLevel level, BlockPos middle, int wide, int down, int up) {
        List<BlockPos> made = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-wide, -down, -wide), middle.offset(wide, up, wide))) {
            if (made(level.getBlockState(at))) {
                made.add(at.immutable());
            }
        }
        return made;
    }

    static List<BlockPos> burns(ServerLevel level, BlockPos middle, int wide, int down, int up) {
        return grown(level, middle, wide, down, up, false);
    }

    static List<BlockPos> breaks(ServerLevel level, BlockPos middle, int wide, int up) {
        return grown(level, middle, wide, 0, up, true);
    }

    private static List<BlockPos> grown(ServerLevel level, BlockPos middle, int wide, int down, int up, boolean trunks) {
        List<BlockPos> made = made(level, middle, wide + SPARES_BLOCKS, down, up);
        List<BlockPos> grown = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-wide, -down, -wide), middle.offset(wide, up, wide))) {
            BlockState state = level.getBlockState(at);
            boolean log = state.is(BlockTags.LOGS);
            boolean goes = log ? trunks && crowned(level, at) : state.getBlock() instanceof LeavesBlock ? leaf(state) : state.is(GROWN) && !state.isAir() && state.getFluidState().isEmpty();
            if (goes && at.distToCenterSqr(middle.getX() + 0.5, at.getY() + 0.5, middle.getZ() + 0.5) <= wide * wide && made.stream().noneMatch(near -> near.closerThan(at, SPARES_BLOCKS))) {
                grown.add(at.immutable());
            }
        }
        return grown;
    }

    private static boolean crowned(ServerLevel level, BlockPos log) {
        return BlockPos.betweenClosedStream(log.offset(-3, -1, -3), log.offset(3, CROWN_BLOCKS * 2, 3)).anyMatch(at -> leaf(level.getBlockState(at)));
    }
}
