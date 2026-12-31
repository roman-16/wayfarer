package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Works;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Boats {
    static final int FRONT = 5;
    private static final int HALF = 3;
    private static final double ROOF_ENDS = 1.06;
    private static final int[] TAPERS = {3, 2, 1};
    private static final int WALL = 2;

    private final Hollow hollow;
    private final Sketch sketch;

    Boats(Sketch sketch, Hollow hollow) {
        this.sketch = sketch;
        this.hollow = hollow;
    }

    enum Wood {
        DARK(Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.WHITE_TERRACOTTA),
        OAK(Blocks.OAK_PLANKS, Blocks.OAK_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.OAK_DOOR, Blocks.OAK_TRAPDOOR, Blocks.STRIPPED_BIRCH_WOOD),
        RED(Blocks.MANGROVE_PLANKS, Blocks.MANGROVE_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.STRIPPED_OAK_LOG, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.WHITE_TERRACOTTA),
        SPRUCE(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.STRIPPED_OAK_LOG, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.STRIPPED_BIRCH_WOOD);

        private final Block hull;
        private final Block step;
        private final Block patch;
        private final Block patchStep;
        private final Block keel;
        private final Block door;
        private final Block shutter;
        private final Block wall;

        Wood(Block hull, Block step, Block patch, Block patchStep, Block keel, Block door, Block shutter, Block wall) {
            this.hull = hull;
            this.step = step;
            this.patch = patch;
            this.patchStep = patchStep;
            this.keel = keel;
            this.door = door;
            this.shutter = shutter;
            this.wall = wall;
        }
    }

    private static int half(int along, int back) {
        int fromBow = along + back;
        return fromBow <= 0 ? 0 : fromBow == 1 ? TAPERS[2] : fromBow == 2 ? TAPERS[1] : TAPERS[0];
    }

    private boolean sea(BlockPos at) {
        return out(at) >= 1;
    }

    private double out(BlockPos at) {
        return hollow.out(at.getX() + 0.5, at.getZ() + 0.5);
    }

    private void dry(BlockPos at, BlockState state) {
        if (!sea(at)) {
            sketch.set(at, state);
        }
    }

    private void air(BlockPos at) {
        if (!sea(at)) {
            sketch.set(at, Blocks.AIR);
        }
    }

    void hull(Sketch.Frame frame, Wood wood, int back) {
        for (int along = -back; along <= FRONT; along++) {
            int half = half(along, back);
            for (int across = -HALF; across <= HALF; across++) {
                BlockPos foot = frame.at(across, 0, along);
                int off = Math.abs(across);
                if (off > half || out(foot) >= ROOF_ENDS) {
                    continue;
                }
                if (!sea(foot)) {
                    sketch.set(foot.below(), wood.patch);
                }
                int high = WALL + half - off;
                boolean end = half == 0 || along == -back;
                for (int up = 0; up < high; up++) {
                    boolean shell = off == half || end || up == high - 1;
                    if (shell && (up >= WALL || !sea(foot))) {
                        boolean low = off == half && up < WALL && !end;
                        boolean pane = low && up == 1 && Math.floorMod(along, 4) == 1 && along < FRONT - 1;
                        sketch.set(foot.above(up), pane ? Blocks.GLASS_PANE : low ? up == 0 ? Blocks.COBBLED_DEEPSLATE : wood.wall : Works.mix(foot.above(up), 7) == 0 ? wood.patch : wood.hull);
                    } else if (!shell) {
                        air(foot.above(up));
                    }
                }
                Block step = Works.mix(foot.above(high), 9) == 0 ? wood.patchStep : wood.step;
                BlockState top = across == 0 ? wood.keel.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.front().getAxis()) : Sketch.stairs(step, across > 0 ? frame.left() : frame.right());
                sketch.set(foot.above(high), top);
            }
            if (half > 0) {
                for (int edge = -1; edge <= 1; edge += 2) {
                    BlockPos eave = frame.at(edge * (half + 1), 1, along);
                    dry(eave, Sketch.stairs(wood.step, edge > 0 ? frame.left() : frame.right()));
                }
            }
        }
        bow(frame, wood, back);
        transom(frame, wood);
    }

    private void bow(Sketch.Frame frame, Wood wood, int back) {
        dry(frame.at(0, 0, -back - 1), wood.hull.defaultBlockState());
        dry(frame.at(0, 1, -back - 1), Sketch.stairs(wood.step, frame.front()));
        dry(frame.at(0, WALL + 1, -back), Sketch.stairs(wood.step, frame.front()));
        dry(frame.at(0, WALL + 2, -back + 1), Sketch.stairs(wood.step, frame.front()));
        dry(frame.at(0, WALL + 3, -back + 2), Sketch.stairs(wood.step, frame.front()));
    }

    private void transom(Sketch.Frame frame, Wood wood) {
        int front = FRONT - 1;
        for (int across = -HALF + 1; across <= HALF - 1; across++) {
            for (int up = 0; up < WALL + HALF; up++) {
                if (up <= WALL + HALF - 1 - Math.abs(across)) {
                    air(frame.at(across, up, FRONT));
                    boolean gable = up >= WALL;
                    sketch.set(frame.at(across, up, front), gable ? wood.hull : up == 0 ? Blocks.COBBLED_DEEPSLATE : wood.wall);
                }
            }
        }
        sketch.set(frame.at(0, WALL, front), Blocks.GLASS_PANE);
        sketch.door(frame.at(0, 0, front), frame.front(), wood.door);
        for (int side = -1; side <= 1; side += 2) {
            sketch.set(frame.at(side * 2, 1, front), Blocks.GLASS_PANE);
            sketch.set(frame.at(side * 3, 0, FRONT), wood.keel);
            sketch.set(frame.at(side * 3, 1, FRONT), wood.keel);
        }
        BlockPos beam = frame.at(0, WALL + HALF, FRONT + 1);
        sketch.set(beam, wood.keel.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.front().getAxis()));
        sketch.set(beam.below(), Blocks.CHAIN);
        sketch.set(beam.below(2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int across = -2; across <= 2; across++) {
            sketch.set(frame.at(across, -1, FRONT), wood.patch);
        }
    }

    private void lamp(Sketch.Frame frame, int along) {
        sketch.set(frame.at(0, WALL + 1, along), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void rug(Sketch.Frame frame, Block carpet, int right, int from, int to) {
        for (int along = from; along <= to; along++) {
            sketch.set(frame.at(right, 0, along), carpet);
        }
    }

    private static BlockState facing(Block block, Direction way) {
        return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, way);
    }

    private BlockState net(Direction way) {
        return Things.NET.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, way);
    }

    void builders(Sketch.Frame frame) {
        int back = 6;
        hull(frame, Wood.OAK, back);
        lamp(frame, 0);
        sketch.bed(frame.at(-2, 0, -1), frame.back(), Blocks.BROWN_BED);
        sketch.bed(frame.at(-1, 0, -1), frame.back(), Blocks.BROWN_BED);
        sketch.set(frame.at(2, 0, -2), Blocks.SMITHING_TABLE);
        sketch.set(frame.at(2, 0, -1), Blocks.CRAFTING_TABLE);
        sketch.set(frame.at(2, 0, 0), Blocks.BARREL);
        sketch.set(frame.at(2, 0, 2), Blocks.SMOKER.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, frame.left()));
        sketch.set(frame.at(2, 0, 3), Blocks.BARREL);
        sketch.set(frame.at(2, 1, 3), Blocks.POTTED_FERN);
        sketch.set(frame.at(-2, 0, 2), Sketch.stairs(Blocks.OAK_STAIRS, frame.left()));
        sketch.set(frame.at(-2, 0, 1), Blocks.DECORATED_POT);
        rug(frame, Blocks.BROWN_CARPET, 0, -2, 2);
        BlockPos yard = frame.at(6, 0, 1);
        Direction along = frame.front();
        for (int step = -2; step <= 2; step++) {
            BlockPos keel = yard.relative(along, step);
            sketch.set(keel, Math.abs(step) == 2 ? Sketch.stairs(Blocks.OAK_STAIRS, step < 0 ? along : along.getOpposite()) : Blocks.OAK_SLAB.defaultBlockState());
            if (Math.abs(step) < 2) {
                sketch.set(keel.relative(frame.right()), Sketch.stairs(Blocks.OAK_STAIRS, frame.right()));
                if (step < 1) {
                    sketch.set(keel.relative(frame.left()), Sketch.stairs(Blocks.OAK_STAIRS, frame.left()));
                }
            }
        }
        for (int plank = 0; plank < 3; plank++) {
            sketch.set(frame.at(6, 0, 5 + plank), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, plank == 1 ? SlabType.DOUBLE : SlabType.BOTTOM));
        }
        sketch.set(frame.at(7, 0, 5), facing(Blocks.STONECUTTER, frame.front()));
    }

    void childs(Sketch.Frame frame) {
        int back = 7;
        hull(frame, Wood.SPRUCE, back);
        lamp(frame, 1);
        lamp(frame, -3);
        sketch.bed(frame.at(-2, 0, -3), frame.back(), Blocks.BLUE_BED);
        sketch.bed(frame.at(2, 0, -3), frame.back(), Blocks.BLUE_BED);
        sketch.bed(frame.at(-2, 0, 0), frame.back(), Blocks.YELLOW_BED);
        sketch.set(frame.at(2, 0, 0), Blocks.LOOM.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.left()));
        sketch.set(frame.at(2, 0, 1), Blocks.BARREL);
        sketch.set(frame.at(2, 1, 1), Blocks.CANDLE);
        sketch.set(frame.at(-2, 0, 2), Blocks.DECORATED_POT);
        sketch.set(frame.at(0, 0, -5), Blocks.BARREL);
        rug(frame, Blocks.LIGHT_BLUE_CARPET, 0, -3, 2);
        rug(frame, Blocks.YELLOW_CARPET, -1, 0, 1);
        rack(frame.at(6, 0, -3), frame.front(), 5);
        rack(frame.at(-7, 0, -1), frame.front(), 4);
    }

    void rack(BlockPos from, Direction along, int length) {
        for (int step = 0; step < length; step++) {
            BlockPos at = from.relative(along, step);
            boolean post = step == 0 || step == length - 1;
            for (int up = 0; up < 2; up++) {
                sketch.set(at.above(up), post ? Blocks.SPRUCE_FENCE.defaultBlockState() : net(along.getClockWise()));
            }
            if (!post) {
                continue;
            }
            sketch.set(at.above(2), Blocks.SPRUCE_FENCE);
        }
        for (int step = 1; step < length - 1; step++) {
            sketch.set(from.relative(along, step).above(2), Blocks.SPRUCE_FENCE);
        }
    }

    void twins(Sketch.Frame frame) {
        int back = 6;
        hull(frame, Wood.DARK, back);
        lamp(frame, 0);
        for (int side = -1; side <= 1; side += 2) {
            boolean red = side < 0;
            sketch.bed(frame.at(side * 2, 0, -2), frame.back(), red ? Blocks.RED_BED : Blocks.BLUE_BED);
            sketch.set(frame.at(side * 2, 0, -1), Blocks.BARREL);
            sketch.set(frame.at(side * 2, 1, -1), red ? Blocks.RED_CANDLE : Blocks.BLUE_CANDLE);
            sketch.set(frame.at(side * 2, 0, 1), Sketch.stairs(Blocks.DARK_OAK_STAIRS, side > 0 ? frame.right() : frame.left()));
            rug(frame, red ? Blocks.RED_CARPET : Blocks.BLUE_CARPET, side, -3, 2);
            sketch.set(frame.at(side * 5, 0, 3), Blocks.BARREL);
            sketch.set(frame.at(side * 5, 1, 3), red ? Blocks.POTTED_RED_TULIP : Blocks.POTTED_CORNFLOWER);
        }
        rug(frame, Blocks.BROWN_CARPET, 0, -4, 2);
    }

    void hers(Sketch.Frame frame, int wall) {
        int back = wall + 4;
        hull(frame, Wood.RED, back);
        lamp(frame, 1);
        lamp(frame, -wall + 3);
        sketch.bed(frame.at(-2, 0, 0), frame.front(), Blocks.CYAN_BED);
        sketch.bed(frame.at(2, 0, 0), frame.front(), Blocks.GRAY_BED);
        sketch.set(frame.at(-2, 0, 3), Blocks.BARREL);
        sketch.set(frame.at(2, 0, 3), Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.left()));
        rug(frame, Blocks.CYAN_CARPET, 0, -1, 2);
        for (int along = -wall - 1; along <= -1; along++) {
            for (int across = -2; across <= 2; across++) {
                BlockPos floor = frame.at(across, -1, along);
                if (!sea(floor)) {
                    sketch.set(floor, Math.floorMod(across + along, 2) == 0 ? Blocks.POLISHED_DIORITE : Blocks.POLISHED_DEEPSLATE);
                }
            }
        }
        sketch.set(frame.at(-2, 0, -2), Blocks.CRAFTING_TABLE);
        sketch.set(frame.at(-2, 0, -3), Blocks.BARREL);
        sketch.set(frame.at(-2, 1, -3), Blocks.POTTED_FERN);
        sketch.set(frame.at(2, 0, -3), Blocks.SMOKER.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, frame.left()).setValue(AbstractFurnaceBlock.LIT, true));
        sketch.set(frame.at(2, 0, -2), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        sketch.set(frame.at(2, 1, -2), Blocks.LANTERN);
        rack(frame.at(6, 0, -1), frame.front(), 5);
        sketch.set(frame.at(-5, 0, 3), Blocks.BARREL);
        sketch.set(frame.at(-5, 0, 2), Blocks.BARREL.defaultBlockState());
        sketch.set(frame.at(-5, 1, 3), Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.BOTTOM));
    }

    void guests(Sketch.Frame frame) {
        for (int along = -2; along <= 2; along++) {
            int half = along == -2 ? 0 : 1;
            for (int across = -half - 1; across <= half + 1; across++) {
                BlockPos at = frame.at(across, across == 0 ? 3 : 2, along);
                sketch.set(at, across == 0 ? Blocks.SPRUCE_SLAB.defaultBlockState() : Math.abs(across) > half ? Sketch.stairs(Blocks.SPRUCE_STAIRS, across > 0 ? frame.left() : frame.right())
                        : Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
            }
        }
        for (int[] post : new int[][] {{-2, -1}, {2, -1}, {-2, 2}, {2, 2}}) {
            sketch.set(frame.at(post[0], 0, post[1]), Blocks.SPRUCE_FENCE);
            sketch.set(frame.at(post[0], 1, post[1]), Blocks.SPRUCE_FENCE);
        }
        for (int across = -2; across <= 2; across++) {
            for (int along = -1; along <= 2; along++) {
                sketch.set(frame.at(across, -1, along), Blocks.SPRUCE_PLANKS);
            }
        }
        sketch.bed(frame.at(0, 0, 0), frame.back(), Blocks.WHITE_BED);
        sketch.set(frame.at(1, 0, -1), Blocks.BARREL);
        sketch.set(frame.at(1, 1, -1), Blocks.LANTERN);
        sketch.set(frame.at(-1, 0, 0), Blocks.WHITE_CARPET);
        sketch.set(frame.at(1, 0, 0), Blocks.WHITE_CARPET);
    }
}
