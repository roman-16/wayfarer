package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class Market {
    private static final int FLOOR = Hill.HIGHS[4];
    private static final double FAR = 82.5;
    private static final Block[] CLOTH = {Blocks.RED_WOOL, Blocks.CYAN_WOOL, Blocks.YELLOW_WOOL, Blocks.PURPLE_WOOL, Blocks.GREEN_WOOL, Blocks.ORANGE_WOOL};
    private static final Block[][] WARES = {
            {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK}, {Blocks.CYAN_WOOL, Blocks.PURPLE_WOOL, Blocks.YELLOW_WOOL}, {Blocks.DECORATED_POT, Blocks.FLOWER_POT, Blocks.DECORATED_POT},
            {Blocks.CANDLE, Blocks.LANTERN, Blocks.CANDLE}, {Blocks.POTTED_OXEYE_DAISY, Blocks.POTTED_RED_TULIP, Blocks.POTTED_CORNFLOWER}, {Blocks.WAXED_COPPER_BLOCK, Blocks.WAXED_COPPER_GRATE, Blocks.WAXED_EXPOSED_COPPER}};
    private static final Block[] TRADES = {Blocks.COMPOSTER, Blocks.LOOM, Blocks.STONECUTTER, Blocks.CARTOGRAPHY_TABLE, Blocks.LECTERN, Blocks.SMITHING_TABLE};
    private static final double[] STALLS = {13, 19, 25, 37, 43, 49};
    private static final double WELL = 31;

    private Market() {}

    record Stall(BlockPos counter, Direction front, int kind) {
        BlockPos behind() {
            return counter.relative(front.getOpposite(), 1);
        }

        BlockPos before() {
            return counter.relative(front, 2);
        }
    }

    private static BlockPos at(Frame town, double degrees, double far) {
        double angle = Math.toRadians(degrees);
        return town.at((int) Math.round(Math.sin(angle) * far), FLOOR + 1, (int) Math.round(Math.cos(angle) * far));
    }

    static List<Stall> stalls(Frame town) {
        List<Stall> stalls = new ArrayList<>();
        for (int each = 0; each < STALLS.length; each++) {
            stalls.add(new Stall(at(town, STALLS[each], FAR), STALLS[each] > 45 ? town.left() : town.back(), each));
        }
        return stalls;
    }

    static Stall fish(Frame town) {
        return new Stall(at(town, -14, FAR), town.back(), 1);
    }

    static BlockPos well(Frame town) {
        return at(town, WELL, FAR - 1);
    }

    static BlockPos hearth(Frame town) {
        return at(town, -30, FAR - 2);
    }

    static void build(Sketch sketch, Frame town) {
        for (double degrees = 9; degrees < 52; degrees += 0.5) {
            paves(sketch, town, degrees);
        }
        stalls(town).forEach(stall -> stall(sketch, stall, CLOTH[stall.kind()], WARES[stall.kind()], TRADES[stall.kind()]));
        well(sketch, well(town));
        yard(sketch, town);
    }

    private static void paves(Sketch sketch, Frame town, double degrees) {
        for (double far = 76; far < 86.5; far += 0.5) {
            BlockPos ground = at(town, degrees, far).below();
            sketch.set(ground, Works.mix(ground, 7) == 0 ? Blocks.GRAVEL : Hill.paving(ground));
        }
    }

    private static void stall(Sketch sketch, Stall stall, Block cloth, Block[] wares, Block trade) {
        Direction along = stall.front().getClockWise();
        for (int aside = -2; aside <= 2; aside++) {
            BlockPos counter = stall.counter().relative(along, aside);
            sketch.set(counter, Math.abs(aside) == 2 ? Blocks.SPRUCE_FENCE.defaultBlockState() : Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, stall.front()));
            if (Math.abs(aside) < 2) {
                sketch.set(counter.above(), Houses.turned(wares[aside + 1], stall.front()));
            }
            for (int back = 0; back <= 2; back++) {
                BlockPos post = counter.relative(stall.front(), -back);
                if (Math.abs(aside) == 2 && back != 1) {
                    for (int up = 0; up < 3; up++) {
                        sketch.set(post.above(up), Blocks.SPRUCE_FENCE);
                    }
                }
                sketch.set(post.above(3), aside % 2 == 0 ? cloth : Blocks.WHITE_WOOL);
            }
        }
        sketch.set(stall.counter().relative(stall.front(), -2).relative(along, 1), Houses.turned(trade, stall.front()));
        sketch.set(stall.counter().relative(stall.front(), -2).relative(along, -1), Blocks.HAY_BLOCK);
    }

    private static void well(Sketch sketch, BlockPos middle) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos at = middle.offset(dx, 0, dz);
                int far = Math.max(Math.abs(dx), Math.abs(dz));
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                if (far == 2 && !corner) {
                    sketch.set(at, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.getNearest(-dx, 0, -dz)));
                } else if (far < 2) {
                    sketch.set(at.below(), Blocks.STONE_BRICKS);
                    sketch.set(at, far == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.WATER);
                }
            }
        }
        sketch.set(middle.above(), Blocks.CHISELED_STONE_BRICKS);
        sketch.set(middle.above(2), Blocks.WAXED_OXIDIZED_COPPER_GRATE);
        sketch.set(middle.above(3), Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB);
    }

    private static void yard(Sketch sketch, Frame town) {
        Stall fish = fish(town);
        stall(sketch, fish, Blocks.BLUE_WOOL, new Block[] {Blocks.BARREL, Blocks.DRIED_KELP_BLOCK, Blocks.BARREL}, Blocks.BARREL);
        BlockPos hearth = hearth(town);
        sketch.set(hearth, Blocks.CAMPFIRE);
        sketch.set(hearth.relative(town.front(), 2), Sketch.stairs(Blocks.SPRUCE_STAIRS, town.front()));
        sketch.set(hearth.relative(town.left(), 2), Sketch.stairs(Blocks.SPRUCE_STAIRS, town.left()));
        sketch.set(hearth.relative(town.right(), 2), Sketch.stairs(Blocks.OAK_STAIRS, town.right()));
        BlockPos nets = at(town, -22, FAR);
        for (int aside = 0; aside < 4; aside++) {
            BlockPos foot = nets.relative(town.right(), aside);
            boolean post = aside % 3 == 0;
            sketch.set(foot, post ? Blocks.SPRUCE_FENCE : Blocks.AIR);
            sketch.set(foot.above(), post ? Blocks.SPRUCE_FENCE : Things.NET.get());
            sketch.set(foot.above(2), Blocks.SPRUCE_FENCE);
        }
        BlockPos boat = at(town, -38, FAR - 1);
        for (int along = -2; along <= 2; along++) {
            BlockPos keel = boat.relative(town.front(), along);
            sketch.set(keel.above(), Houses.top(Blocks.SPRUCE_SLAB));
            for (Direction side : List.of(town.left(), town.right())) {
                sketch.set(keel.relative(side), Sketch.stairs(Blocks.SPRUCE_STAIRS, side.getOpposite()));
            }
        }
    }
}
