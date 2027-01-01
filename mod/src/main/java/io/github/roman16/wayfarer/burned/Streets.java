package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

final class Streets {
    static final int FLAT = 50;
    static final int REACH = 96;
    static final int WALL = 88;
    private static final double RING = 29;
    private static final int CLEARED = 40;
    private static final int GATE_HALF = 2;
    private static final int GATE_HIGH = 6;
    private static final int GATE_TOWER = 5;
    private static final int GREEN = 16;
    private static final int SQUARE = 14;

    private Streets() {}

    static boolean street(int right, int out) {
        double away = Math.hypot(right, out);
        boolean round = Math.abs(away - RING) < 1.9 + Math.sin(Math.atan2(out, right) * 5) * 0.4;
        return away < SQUARE || Math.abs(right - Math.sin(out * 0.09) * 1.6) < 2.4 || Math.abs(out - Math.sin(right * 0.08) * 1.6) < 2.1 || round;
    }

    private static Block paving(BlockPos at) {
        return switch (Works.mix(at, 9)) {
            case 0, 1 -> Blocks.COBBLESTONE;
            case 2 -> Blocks.GRAVEL;
            case 3 -> Blocks.COARSE_DIRT;
            case 4 -> Blocks.ANDESITE;
            case 5 -> Blocks.GRAY_CONCRETE_POWDER;
            default -> Blocks.DIRT_PATH;
        };
    }

    static void middle(ServerLevel level, Sketch sketch, Frame town) {
        for (int right = -FLAT; right <= FLAT; right++) {
            for (int out = -FLAT; out <= FLAT; out++) {
                if (Math.hypot(right, out) > FLAT) {
                    continue;
                }
                BlockPos top = town.at(right, 0, out);
                clear(level, sketch, top, top.getY() + CLEARED);
                for (int down = 1; down < CLEARED && !level.getBlockState(top.below(down)).isSolidRender(level, top.below(down)); down++) {
                    sketch.set(top.below(down), Blocks.DIRT);
                }
                dress(sketch, top, street(right, out));
            }
        }
        lamps(sketch, town);
    }

    static void city(ServerLevel level, Sketch sketch, Frame town, Ground ground) {
        for (int right = -REACH; right <= REACH; right++) {
            for (int out = -REACH; out <= REACH; out++) {
                double away = Math.hypot(right, out);
                if (away <= FLAT || away > REACH) {
                    continue;
                }
                BlockPos column = town.at(right, 0, out);
                int was = ground.was(right, out);
                BlockPos top = column.atY(ground.height(right, out));
                clear(level, sketch, top, Math.max(was, top.getY()) + CLEARED);
                for (int y = was; y < top.getY(); y++) {
                    sketch.set(column.atY(y), Blocks.DIRT);
                }
                double green = (away - (REACH - GREEN)) / GREEN;
                if (street(right, out) && Works.mix(top.above(), 100) / 100.0 > green) {
                    dress(sketch, top, true);
                } else if (Works.mix(top, 100) / 100.0 > green) {
                    dress(sketch, top, false);
                } else if (was != top.getY()) {
                    sketch.set(top, Blocks.GRASS_BLOCK);
                }
            }
        }
        wall(sketch, town, ground);
    }

    private static void clear(ServerLevel level, Sketch sketch, BlockPos top, int to) {
        for (int y = to; y > top.getY(); y--) {
            if (!level.isEmptyBlock(top.atY(y))) {
                sketch.set(top.atY(y), Blocks.AIR);
            }
        }
    }

    private static void dress(Sketch sketch, BlockPos top, boolean street) {
        if (street) {
            sketch.set(top, paving(top));
            return;
        }
        Block earth = Soot.ground(top);
        sketch.set(top, earth);
        if (earth == Blocks.COARSE_DIRT || earth == Blocks.GRASS_BLOCK) {
            if (Soot.blooms(top)) {
                sketch.set(top.above(), Things.FIREWEED.get());
            } else if (earth == Blocks.GRASS_BLOCK && Works.mix(top.above(5), 3) == 0) {
                sketch.set(top.above(), Blocks.SHORT_GRASS);
            }
        }
    }

    private static void lamps(Sketch sketch, Frame town) {
        for (int[] lamp : new int[][] {{-4, 13}, {4, -13}, {13, 4}, {-13, -4}, {4, 28}, {-4, -28}, {-29, 4}, {29, -4}, {-4, 42}, {4, 46}}) {
            BlockPos foot = town.at(lamp[0], 1, lamp[1]);
            sketch.set(foot, Blocks.STRIPPED_OAK_LOG);
            sketch.set(foot.above(), Blocks.OAK_FENCE);
            sketch.set(foot.above(2), Blocks.OAK_FENCE);
            Direction arm = lamp[0] > 0 ? town.left() : town.right();
            sketch.set(foot.above(3), Blocks.OAK_FENCE);
            sketch.set(foot.above(3).relative(arm), Blocks.OAK_FENCE);
            sketch.set(foot.above(2).relative(arm), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }

    private static void wall(Sketch sketch, Frame town, Ground ground) {
        for (int right = -REACH; right <= REACH; right++) {
            for (int out = -REACH; out <= REACH; out++) {
                double off = Math.abs(Math.hypot(right, out) - WALL);
                if (off > 1.4 || Math.abs(right) < GATE_TOWER + GATE_HALF && out > 0 || street(right, out)) {
                    continue;
                }
                BlockPos foot = town.at(right, 0, out).atY(ground.height(right, out));
                double fallen = Soot.noise(foot.atY(0), 0.11);
                int stands = (int) Math.round(3.5 + fallen * 6 - off) + Works.mix(foot, 2);
                for (int up = -2; up <= stands; up++) {
                    sketch.set(foot.above(up), Soot.stone(foot.above(up), up));
                }
                if (stands > 0 && Works.mix(foot.above(3), 3) == 0) {
                    sketch.set(foot.above(stands + 1), Soot.slab(Soot.stone(foot.above(stands), stands)));
                }
            }
        }
        gate(sketch, new Frame(town.at(0, 0, WALL).atY(ground.height(0, WALL)), town.front()));
    }

    private static void gate(Sketch sketch, Frame gate) {
        for (int flank : new int[] {-1, 1}) {
            for (int right = 0; right < GATE_TOWER; right++) {
                for (int out = -2; out <= 2; out++) {
                    boolean shell = right == 0 || right == GATE_TOWER - 1 || Math.abs(out) == 2;
                    BlockPos foot = gate.at(flank * (GATE_HALF + 1 + right), 0, out);
                    int stands = flank < 0 ? 12 - Math.max(0, right + out) : 8 + Works.mix(foot, 3) - Math.max(0, right - out);
                    for (int up = -3; up <= (shell ? stands : 0); up++) {
                        BlockPos at = foot.above(up);
                        boolean slit = Math.abs(out) == 2 && right == 2 && (up % 5 == 3 || up % 5 == 4) && up > 0;
                        sketch.set(at, slit ? Blocks.AIR : Soot.stone(at, up));
                    }
                }
            }
        }
        for (int right = -GATE_HALF; right <= GATE_HALF; right++) {
            for (int out = -1; out <= 1; out++) {
                for (int up = GATE_HIGH - 1; up <= GATE_HIGH + 2; up++) {
                    BlockPos at = gate.at(right, up, out);
                    if (up == GATE_HIGH - 1 ? Math.abs(right) == GATE_HALF : up <= GATE_HIGH || Works.mix(at, 4) > up - GATE_HIGH) {
                        Direction inward = right > 0 ? gate.right() : gate.left();
                        BlockState stone = Soot.stone(at, up).defaultBlockState();
                        sketch.set(at, up == GATE_HIGH - 1 ? Soot.under(Soot.step(stone.getBlock()), inward) : stone);
                    }
                }
            }
        }
    }
}
