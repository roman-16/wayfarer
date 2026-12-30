package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.walk.Raven;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

final class Hut {
    private static final int DEEP = 3;
    private static final int HIGH = 3;
    private static final int WIDE = 3;

    private Hut() {}

    static BlockPos perch(ServerLevel level, Trip.Station station) {
        Direction back = station.facing();
        return Land.ground(level, station.at().getX(), station.at().getZ()).above(HIGH + 1).relative(back, 1);
    }

    static void raise(ServerLevel level, Trip.Station station) {
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ());
        Direction back = station.facing();
        Direction side = back.getClockWise();
        Works.clear(level, middle.above(), WIDE + 3, 12);
        for (int aside = -WIDE; aside <= WIDE; aside++) {
            for (int deep = -DEEP; deep <= DEEP; deep++) {
                BlockPos at = middle.relative(side, aside).relative(back, deep);
                boolean wall = Math.abs(aside) == WIDE || Math.abs(deep) == DEEP;
                boolean corner = Math.abs(aside) == WIDE && Math.abs(deep) == DEEP;
                int rot = Works.mix(at.atY(7), 10);
                Works.set(level, at, wall ? Blocks.COBBLESTONE.defaultBlockState() : (rot < 2 ? Blocks.COARSE_DIRT : rot < 4 ? Blocks.MOSS_BLOCK : Blocks.SPRUCE_PLANKS).defaultBlockState());
                Works.foot(level, at, Blocks.COBBLESTONE.defaultBlockState());
                for (int up = 1; up <= HIGH + 3; up++) {
                    Works.set(level, at.above(up), Blocks.AIR);
                }
                boolean door = deep == -DEEP && aside == 0;
                boolean window = Math.abs(aside) == WIDE && deep == 0 || deep == DEEP && Math.abs(aside) == 1;
                int stands = corner ? HIGH : HIGH - (aside > 0 && deep < 1 ? Works.mix(at, 3) : 0);
                for (int up = 1; wall && up <= stands; up++) {
                    if (door && up < 3 || window && up == 2) {
                        continue;
                    }
                    BlockState beam = Blocks.SPRUCE_LOG.defaultBlockState();
                    Works.set(level, at.above(up), corner ? beam : up == 1 ? (rot < 5 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
                }
            }
        }
        for (int deep = -DEEP - 1; deep <= DEEP + 1; deep++) {
            for (int aside = -WIDE - 1; aside <= WIDE + 1; aside++) {
                int up = HIGH + 1 + (WIDE + 1 - Math.abs(aside)) / 2;
                BlockPos at = middle.relative(side, aside).relative(back, deep).above(up);
                boolean fallen = aside > -1 && deep < 1 && Works.mix(at, 5) != 0 || Works.mix(at, 9) == 0;
                if (!fallen) {
                    boolean half = (WIDE + 1 - Math.abs(aside)) % 2 == 0;
                    Works.set(level, at, half ? Blocks.SPRUCE_SLAB.defaultBlockState() : Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                } else if (Works.mix(at, 3) == 0 && Math.abs(aside) < WIDE && Math.abs(deep) < DEEP) {
                    Works.set(level, middle.relative(side, aside).relative(back, deep).above(), Blocks.SPRUCE_SLAB);
                }
            }
        }
        for (int aside = -WIDE; aside <= WIDE; aside++) {
            Works.set(level, middle.relative(side, aside).relative(back, 1).above(HIGH), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis()));
        }
        furnish(level, middle, back, side);
        Works.spawn(level, Things.RAVEN.get(), Vec3.atBottomCenterOf(perch(level, station)), back.getOpposite().toYRot(), Raven::perch);
    }

    private static void furnish(ServerLevel level, BlockPos middle, Direction back, Direction side) {
        BlockPos floor = middle.above();
        Works.set(level, floor.relative(back, 2).relative(side, -2), Blocks.CAULDRON);
        Works.set(level, floor.relative(back, 2), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, back));
        level.setBlockAndUpdate(floor.relative(back, 2).relative(side, 2), Blocks.BARREL.defaultBlockState());
        Works.set(level, floor.relative(side, -2), Blocks.HAY_BLOCK);
        Works.set(level, floor.relative(side, -2).relative(back, -1), Blocks.BROWN_CARPET);
        Works.set(level, floor.relative(back, 2).relative(side, 1), Blocks.POTTED_DEAD_BUSH);
        Works.set(level, floor.relative(back, 2).relative(side, 2).above(), Blocks.CANDLE);
        Works.set(level, floor.relative(back, 2).relative(side, -2).above(2), Blocks.COBWEB);
        Works.set(level, floor.relative(side, 2).relative(back, -2), Blocks.FERN);
        Works.set(level, floor.relative(side, 1).relative(back, -1), Blocks.SHORT_GRASS);
        level.setBlock(middle.relative(side, 1).relative(back, -1), Blocks.MOSS_BLOCK.defaultBlockState(), Works.FLAGS);
        level.setBlock(middle.relative(side, 2).relative(back, -2), Blocks.MOSS_BLOCK.defaultBlockState(), Works.FLAGS);
        BlockPos stump = Land.ground(level, middle.relative(back, -6).relative(side, 3).getX(), middle.relative(back, -6).relative(side, 3).getZ()).above();
        Works.set(level, stump, Blocks.SPRUCE_LOG);
        Works.trample(level, middle.relative(back, -5).above(), 3);
    }
}
