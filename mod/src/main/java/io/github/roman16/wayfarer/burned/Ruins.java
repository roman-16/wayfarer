package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class Ruins {
    private static final int BASE = 5;

    private Ruins() {}

    static void stand(Sketch sketch, Frame frame, Lot lot, int high) {
        int wide = lot.wide();
        int deep = lot.deep();
        for (int right = -wide; right <= wide; right++) {
            for (int out = -deep; out <= deep; out++) {
                BlockPos floor = frame.at(right, 0, out);
                if (Math.abs(right) == wide || Math.abs(out) == deep) {
                    wall(sketch, lot, floor, right, out, high);
                } else {
                    rubble(sketch, lot, floor);
                }
            }
        }
        for (int beam = 1 - deep; beam < deep && high > 6; beam += 3) {
            int length = 1 + Works.mix(frame.at(beam, 0, 3), wide);
            for (int each = 0; each < length; each++) {
                sketch.set(frame.at(wide - 1 - each, 4, beam), Soot.beam(Blocks.STRIPPED_DARK_OAK_LOG, frame.right().getAxis()));
            }
        }
        if (lot.kind() % 3 != 1) {
            chimney(sketch, frame, lot, high + 4);
        }
    }

    private static void wall(Sketch sketch, Lot lot, BlockPos floor, int right, int out, int high) {
        boolean corner = Math.abs(right) == lot.wide() && Math.abs(out) == lot.deep();
        double angle = Math.atan2(out, right);
        double share = 0.62 + 0.38 * Math.sin(angle * 2 + lot.kind()) * Math.sin(angle + lot.kind() * 0.37) + (corner ? 0.2 : 0);
        if (out == -lot.deep()) {
            share += 0.25 * (1 - Math.abs(right) / (double) lot.wide());
        }
        int stands = (int) Math.round(Math.clamp(high * share + Works.mix(floor, 3) - 1, 1, high + 3));
        boolean door = out == lot.deep() && right == 0;
        int along = Math.abs(out) == lot.deep() ? right : out;
        for (int down = 0; down <= BASE; down++) {
            sketch.set(floor.below(down), Soot.stone(floor.below(down), 0));
        }
        for (int up = 1; up <= stands; up++) {
            BlockPos at = floor.above(up);
            boolean window = !corner && !(door && up < 4) && Math.floorMod(along, 3) == 0 && (up % 4 == 2 || up % 4 == 3);
            sketch.set(at, door && up < 3 || window && up < stands ? Blocks.AIR : Soot.stone(at, window ? up + 4 : up));
        }
        if (stands > 1 && Works.mix(floor.above(4), 3) == 0) {
            sketch.set(floor.above(stands + 1), Soot.slab(Soot.stone(floor.above(stands), stands)));
        }
    }

    private static void rubble(Sketch sketch, Lot lot, BlockPos floor) {
        Block ground = Soot.ground(floor.above(11));
        sketch.set(floor, ground == Blocks.GRASS_BLOCK ? Blocks.COARSE_DIRT : ground);
        sketch.set(floor.above(), Blocks.AIR);
        int lies = Works.mix(floor.above(lot.kind() % 7), 30);
        if (lies < 4) {
            sketch.set(floor.above(), Soot.stone(floor, 6));
            if (lies == 0) {
                sketch.set(floor.above(2), Soot.slab(Soot.stone(floor, 6)));
            }
        } else if (lies < 6) {
            sketch.set(floor.above(), Soot.beam(Blocks.STRIPPED_DARK_OAK_LOG, lies == 4 ? Direction.Axis.X : Direction.Axis.Z));
        } else if (lies < 13 && ground != Blocks.BLACK_CONCRETE_POWDER) {
            sketch.set(floor, Blocks.COARSE_DIRT);
            sketch.set(floor.above(), Things.FIREWEED.get());
        }
    }

    static void chimney(Sketch sketch, Frame frame, Lot lot, int top) {
        int right = lot.flank() * (lot.wide() + 1);
        for (int up = -2; up <= top; up++) {
            for (int thick = 0; thick < (up < 4 ? 2 : 1); thick++) {
                BlockPos at = frame.at(right, up, -thick);
                sketch.set(at, Soot.stone(at, up + 5));
            }
        }
        sketch.set(frame.at(right, top + 1, 0), Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
    }
}
