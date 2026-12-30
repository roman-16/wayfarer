package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

final class Pitch {
    private static final BlockState WHITE = Blocks.WHITE_WOOL.defaultBlockState();
    private static final BlockState[] CLOTH = {Blocks.CYAN_WOOL.defaultBlockState(), Blocks.LIGHT_BLUE_WOOL.defaultBlockState(), Blocks.BROWN_WOOL.defaultBlockState()};
    private static final BlockState[] RUGS = {Blocks.CYAN_CARPET.defaultBlockState(), Blocks.ORANGE_CARPET.defaultBlockState(), Blocks.RED_CARPET.defaultBlockState(), Blocks.WHITE_CARPET.defaultBlockState()};
    private static final int MAST = 7;

    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final UnaryOperator<BlockPos> feet;
    private final ServerLevel level;

    private Pitch(ServerLevel level, UnaryOperator<BlockPos> feet) {
        this.level = level;
        this.feet = feet;
    }

    static Pitch level(ServerLevel level, int y) {
        return new Pitch(level, near -> near.atY(y));
    }

    static Pitch lie(ServerLevel level) {
        return new Pitch(level, near -> Land.ground(level, near.getX(), near.getZ()).above());
    }

    Map<BlockPos, BlockState> blocks() {
        return blocks;
    }

    BlockPos ground(BlockPos near) {
        return feet.apply(near);
    }

    private void set(BlockPos at, BlockState state) {
        blocks.put(at.immutable(), state);
    }

    private static BlockPos at(BlockPos door, Direction back, int aside, int up, int deep) {
        return door.relative(back, deep).relative(back.getClockWise(), aside).above(up);
    }

    void fire(BlockPos middle) {
        BlockPos fire = ground(middle);
        set(fire, Blocks.CAMPFIRE.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos seat = ground(middle.relative(side, 3).relative(side.getClockWise(), 1));
            set(seat, Blocks.STRIPPED_ACACIA_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getClockWise().getAxis()));
            BlockPos beside = ground(middle.relative(side, 3));
            set(beside, side.getAxis() == Direction.Axis.X ? RUGS[1] : RUGS[0]);
        }
        set(ground(middle.offset(2, 0, 2)), Blocks.DECORATED_POT.defaultBlockState());
        set(ground(middle.offset(-2, 0, 2)), Blocks.CAULDRON.defaultBlockState());
    }

    void ridge(BlockPos door, Direction back, int colour) {
        BlockPos foot = ground(door);
        for (int deep = 0; deep < 5; deep++) {
            BlockState cloth = deep % 2 == 0 ? CLOTH[colour] : WHITE;
            for (int side = -1; side <= 1; side += 2) {
                set(at(foot, back, side * 2, 0, deep), cloth);
                set(at(foot, back, side * 2, -1, deep), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                set(at(foot, back, side, 1, deep), cloth);
            }
            set(at(foot, back, 0, 2, deep), cloth);
            if (deep < 4) {
                set(at(foot, back, 0, 0, deep), RUGS[(colour + deep) % RUGS.length]);
            }
        }
        for (int aside = -1; aside <= 1; aside++) {
            set(at(foot, back, aside, 0, 4), CLOTH[colour]);
        }
        set(at(foot, back, 0, 1, 4), CLOTH[colour]);
        set(at(foot, back, 1, 0, 3), Blocks.BARREL.defaultBlockState());
        set(at(foot, back, -1, 0, 3), RUGS[(colour + 1) % RUGS.length]);
        set(at(foot, back, -1, 0, 2), RUGS[(colour + 1) % RUGS.length]);
    }

    void round(BlockPos door, Direction back, int colour) {
        BlockPos middle = ground(door.relative(back, 3));
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double out = Math.hypot(dx, dz);
                BlockPos foot = middle.offset(dx, 0, dz);
                boolean way = foot.relative(back, 3).equals(middle);
                if (out < 3.3 && out > 2.3) {
                    set(foot.below(), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                    if (!way) {
                        set(foot, WHITE);
                        set(foot.above(), WHITE);
                    }
                    set(foot.above(2), CLOTH[colour]);
                } else if (out <= 2.3) {
                    set(foot, RUGS[Math.floorMod(dx + dz + colour, 2) == 0 ? 2 : 1]);
                    if (out > 1.2) {
                        set(foot.above(3), WHITE);
                    } else {
                        set(foot.above(4), CLOTH[colour]);
                    }
                }
            }
        }
        set(middle.above(3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(middle.relative(back, 2), Blocks.BOOKSHELF.defaultBlockState());
        set(middle.relative(back.getClockWise(), 2), Blocks.BARREL.defaultBlockState());
    }

    void awning(BlockPos door, Direction back, int colour) {
        BlockPos foot = ground(door);
        for (int aside = -2; aside <= 2; aside++) {
            for (int deep = 0; deep < 4; deep++) {
                if (Math.abs(aside) == 2 && (deep == 0 || deep == 3)) {
                    set(at(foot, back, aside, 0, deep), Blocks.ACACIA_FENCE.defaultBlockState());
                    set(at(foot, back, aside, 1, deep), Blocks.ACACIA_FENCE.defaultBlockState());
                }
                set(at(foot, back, aside, deep == 0 ? 2 : 2, deep), Math.floorMod(aside, 2) == 0 ? CLOTH[colour] : WHITE);
            }
        }
        set(at(foot, back, -1, 0, 3), Blocks.LOOM.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, back.getOpposite()));
        set(at(foot, back, 0, 0, 3), Blocks.DECORATED_POT.defaultBlockState());
        set(at(foot, back, 1, 0, 3), Blocks.BARREL.defaultBlockState());
        set(at(foot, back, 1, 1, 3), Blocks.POTTED_DEAD_BUSH.defaultBlockState());
        set(at(foot, back, 0, 0, 1), RUGS[2]);
        set(at(foot, back, 1, 0, 1), RUGS[1]);
        set(at(foot, back, 0, 0, 2), RUGS[2]);
    }

    void mast(BlockPos near) {
        BlockPos foot = ground(near);
        for (int up = 0; up < MAST; up++) {
            set(foot.above(up), Blocks.ACACIA_FENCE.defaultBlockState());
        }
        for (int out = 1; out <= 3; out++) {
            set(foot.above(MAST - 1).east(out), out % 2 == 0 ? WHITE : CLOTH[0]);
            if (out < 3) {
                set(foot.above(MAST - 2).east(out), out % 2 == 0 ? CLOTH[1] : WHITE);
            }
        }
        set(foot.above(MAST), Blocks.LANTERN.defaultBlockState());
    }

    BlockPos post(BlockPos near) {
        BlockPos foot = ground(near);
        set(foot, Blocks.ACACIA_FENCE.defaultBlockState());
        return foot;
    }

    boolean free() {
        return blocks.entrySet().stream().allMatch(planned -> planned.getValue().is(Blocks.SMOOTH_SANDSTONE) || level.getBlockState(planned.getKey()).is(planned.getValue().getBlock()) || !Ground.built(level, planned.getKey()));
    }

    void raise() {
        blocks.forEach((at, state) -> {
            if (state.isCollisionShapeFullBlock(level, at) && blocks.get(at.below()) == null && at.getY() <= ground(at).getY()) {
                Works.foot(level, at, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            }
            level.setBlock(at, Block.updateFromNeighbourShapes(state, level, at), Block.UPDATE_ALL);
        });
        blocks.forEach((at, state) -> {
            if (state.getBlock() instanceof FenceBlock) {
                Works.join(level, at, state);
            }
        });
    }

    void strike() {
        List<BlockPos> order = new ArrayList<>(blocks.keySet());
        order.sort(Comparator.comparingInt((BlockPos at) -> at.getY()).reversed());
        for (BlockPos at : order) {
            BlockState placed = blocks.get(at);
            BlockState now = level.getBlockState(at);
            if (!now.is(placed.getBlock()) || placed.is(Blocks.SMOOTH_SANDSTONE)) {
                continue;
            }
            if (placed.is(Blocks.CAMPFIRE)) {
                level.setBlock(at, now.setValue(CampfireBlock.LIT, false), Works.FLAGS);
            } else if (!placed.is(Blocks.RED_CARPET)) {
                level.removeBlockEntity(at);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Works.FLAGS);
            }
        }
    }
}
