package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;

final class Hill {
    static final int PLAZA = 30;
    static final int REACH = 104;
    static final int STAIRS = 3;
    static final int WALL = 88;
    static final int[] HIGHS = {PLAZA, 24, 17, 10, 4};
    static final int[] RINGS = {24, 40, 56, 72, WALL};
    private static final int BASE = 92;
    private static final int STEPS = 98;
    private static final int CLEARED = 40;
    private static final int FOOTING = 3;
    private static final int SIDE_HALF = 1;
    private static final double STREET = 4.6;
    private static final double[][] CLIMB = {{18, PLAZA}, {25, 24}, {29, 24}, {40, 17}, {45, 17}, {56, 10}, {61, 10}, {72, 4}, {77, 4}, {96, 0}};
    private static final double[][] SIDE = {{18, PLAZA}, {25, 24}};

    private Hill() {}

    static int ring(double away) {
        int ring = 0;
        while (ring < RINGS.length && away > RINGS[ring]) {
            ring++;
        }
        return ring;
    }

    private static int climbs(double[][] points, int at) {
        for (int each = 1; each < points.length; each++) {
            if (at <= points[each][0]) {
                double share = Mth.clamp((at - points[each - 1][0]) / (points[each][0] - points[each - 1][0]), 0, 1);
                return (int) Math.round(Mth.lerp(share, points[each - 1][1], points[each][1]));
            }
        }
        return (int) points[points.length - 1][1];
    }

    static boolean stairs(int right, int out) {
        return Math.abs(right) <= STAIRS && out >= CLIMB[0][0];
    }

    static boolean side(int right, int out) {
        return Math.abs(out) <= SIDE_HALF && right <= -SIDE[0][0] && right >= -SIDE[1][0];
    }

    static int height(int right, int out) {
        if (stairs(right, out)) {
            return climbs(CLIMB, out);
        }
        if (side(right, out)) {
            return climbs(SIDE, -right);
        }
        int ring = ring(Math.hypot(right, out));
        return ring == RINGS.length ? 0 : HIGHS[ring];
    }

    static boolean street(int right, int out) {
        double away = Math.hypot(right, out);
        boolean round = false;
        for (int ring = 0; ring < RINGS.length - 1; ring++) {
            round |= away > RINGS[ring] + 0.5 && away < RINGS[ring] + STREET;
        }
        return stairs(right, out) || side(right, out) || round || away < RINGS[0];
    }

    static Block stone(BlockPos at) {
        return switch (Works.mix(at, 9)) {
            case 0 -> Blocks.CRACKED_STONE_BRICKS;
            case 1, 2 -> Blocks.ANDESITE;
            case 3 -> Blocks.COBBLESTONE;
            default -> Blocks.STONE_BRICKS;
        };
    }

    static Block paving(BlockPos at) {
        return switch (Works.mix(at, 8)) {
            case 0, 1 -> Blocks.COBBLESTONE;
            case 2 -> Blocks.ANDESITE;
            case 3 -> Blocks.STONE;
            default -> Blocks.STONE_BRICKS;
        };
    }

    static int top(ServerLevel level, Frame town, int right, int out) {
        BlockPos column = town.at(right, 0, out);
        double share = Mth.smoothstep(Math.clamp((Math.hypot(right, out) - BASE) / (REACH - BASE), 0, 1));
        return (int) Math.round(Mth.lerp(share, town.origin().getY() + height(right, out), share == 0 ? 0 : Land.ground(level, column.getX(), column.getZ()).getY()));
    }

    private static int least(int right, int out) {
        int least = Integer.MAX_VALUE;
        for (Direction way : Direction.Plane.HORIZONTAL) {
            least = Math.min(least, height(right + way.getStepX(), out + way.getStepZ()));
        }
        return least;
    }

    static Sketch body(ServerLevel level, Frame town) {
        Sketch sketch = new Sketch();
        for (int right = -REACH; right <= REACH; right++) {
            for (int out = -REACH; out <= REACH; out++) {
                if (Math.hypot(right, out) > REACH) {
                    continue;
                }
                BlockPos column = town.at(right, 0, out);
                int was = Land.ground(level, column.getX(), column.getZ()).getY();
                int top = top(level, town, right, out);
                for (int y = Math.max(was, top) + CLEARED; y > top; y--) {
                    if (!level.isEmptyBlock(column.atY(y))) {
                        sketch.set(column.atY(y), Blocks.AIR);
                    }
                }
                double away = Math.hypot(right, out);
                boolean inside = away <= WALL;
                int ring = ring(away);
                boolean edge = inside && ring < RINGS.length && away > RINGS[ring] - 1.5;
                int shows = town.origin().getY() + least(right, out);
                for (int y = was - FOOTING; y < top; y++) {
                    sketch.set(column.atY(y), inside && y >= shows ? stone(column.atY(y)) : top - y < 4 ? Blocks.DIRT : Blocks.STONE);
                }
                BlockPos at = column.atY(top);
                int kind = Works.mix(column, 5);
                sketch.set(at, street(right, out) ? paving(at) : edge ? stone(at) : !inside ? Blocks.GRASS_BLOCK : kind == 0 ? Blocks.COARSE_DIRT : kind < 3 ? paving(at) : Blocks.GRASS_BLOCK);
            }
        }
        return sketch;
    }

    static void walls(Sketch sketch, Frame town) {
        for (int ring = 0; ring < RINGS.length; ring++) {
            boolean outer = ring == RINGS.length - 1;
            int stands = HIGHS[ring] + (outer ? 3 : 1);
            for (int right = -RINGS[ring] - 1; right <= RINGS[ring] + 1; right++) {
                for (int out = -RINGS[ring] - 1; out <= RINGS[ring] + 1; out++) {
                    double off = Math.hypot(right, out) - RINGS[ring];
                    if (off < -0.9 || off > 0.1 || stairs(right, out) || side(right, out)) {
                        continue;
                    }
                    for (int up = HIGHS[ring] + 1; up <= stands; up++) {
                        sketch.set(town.at(right, up, out), stone(town.at(right, up, out)));
                    }
                    if (outer && Math.floorMod(right + out, 3) != 0) {
                        sketch.set(town.at(right, stands + 1, out), Blocks.STONE_BRICKS);
                    }
                }
            }
        }
        steps(sketch, town);
        gate(sketch, town);
        double[] spots = {0.25, 0.5, 0.75, 1, 1.25, 1.5, 1.75};
        for (double spot : spots) {
            double angle = Math.PI * (0.5 + spot);
            tower(sketch, town, (int) Math.round(Math.cos(angle) * WALL), (int) Math.round(Math.sin(angle) * WALL), -2, 3, 13, 7, Blocks.WAXED_WEATHERED_CUT_COPPER, false);
        }
    }

    private static void steps(Sketch sketch, Frame town) {
        for (int out = (int) CLIMB[0][0]; out <= STEPS; out++) {
            for (int right = -STAIRS; right <= STAIRS; right++) {
                if (height(right, out + 1) < height(right, out)) {
                    sketch.set(town.at(right, height(right, out), out), Sketch.stairs(Blocks.STONE_BRICK_STAIRS, town.back()));
                }
            }
            if (out % 9 == 4) {
                for (int flank : new int[] {-STAIRS - 1, STAIRS + 1}) {
                    int up = Math.max(height(STAIRS, out), height(flank, out));
                    sketch.set(town.at(flank, up + 1, out), Blocks.STONE_BRICK_WALL);
                    sketch.set(town.at(flank, up + 2, out), Blocks.STONE_BRICK_WALL);
                    sketch.set(town.at(flank, up + 3, out), Blocks.LANTERN);
                }
            }
        }
        for (int right = (int) SIDE[0][0]; right <= (int) SIDE[1][0]; right++) {
            for (int out = -SIDE_HALF; out <= SIDE_HALF; out++) {
                if (height(-right - 1, out) < height(-right, out)) {
                    sketch.set(town.at(-right, height(-right, out), out), Sketch.stairs(Blocks.STONE_BRICK_STAIRS, town.right()));
                }
            }
        }
    }

    private static void gate(Sketch sketch, Frame town) {
        for (int flank : new int[] {-7, 7}) {
            tower(sketch, town, flank, WALL, -2, 3, 16, 9, Blocks.WAXED_OXIDIZED_CUT_COPPER, true);
        }
        for (int right = -STAIRS - 1; right <= STAIRS + 1; right++) {
            for (int out = WALL - 1; out <= WALL + 1; out++) {
                for (int up = 9 - Math.abs(right) / 2; up <= 13; up++) {
                    sketch.set(town.at(right, up, out), stone(town.at(right, up, out)));
                }
            }
        }
        sketch.set(town.at(0, 8, WALL), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    static Block pale(BlockPos at) {
        double worn = Math.sin(at.getX() * 0.31 + at.getY() * 0.17) + Math.sin(at.getZ() * 0.27 - at.getY() * 0.23);
        return worn > 1.3 ? Blocks.POLISHED_DIORITE : worn < -1.4 ? Blocks.DIORITE : Blocks.CALCITE;
    }

    static void tower(Sketch sketch, Frame town, int right, int out, int from, int radius, int tall, int cone, Block roof, boolean white) {
        for (int across = -radius - 2; across <= radius + 2; across++) {
            for (int along = -radius - 2; along <= radius + 2; along++) {
                double away = Math.hypot(across, along);
                for (int up = from; up <= tall + 3; up++) {
                    BlockPos at = town.at(right + across, up, out + along);
                    boolean flares = up >= tall;
                    double size = flares ? radius + 1.3 : radius + 0.3;
                    boolean merlon = up < tall + 3 || cone > 0 || Math.floorMod(across + along, 2) == 0;
                    if (away > size || !merlon) {
                        continue;
                    }
                    boolean shell = away > size - 1.2;
                    boolean slit = shell && !flares && Math.floorMod(up - from, 7) == 6 && (across == 0 || along == 0);
                    sketch.set(at, slit ? Blocks.GLASS_PANE : shell ? white && up > from + 9 && Math.floorMod(up, 12) != 0 ? pale(at) : stone(at) : up == tall ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                }
                for (int up = 0; up < cone; up++) {
                    double size = (radius + 2.0) * (1 - up / (double) cone);
                    if (away <= size && away > size - 2.2) {
                        sketch.set(town.at(right + across, tall + 4 + up, out + along), roof);
                    }
                }
            }
        }
        if (cone > 0) {
            sketch.set(town.at(right, tall + 4 + cone, out), Blocks.LIGHTNING_ROD);
        }
    }
}
