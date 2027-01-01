package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.phys.Vec3;

final class Belfry {
    static final int ARCHES = 4;
    static final int EDGE = 9;
    static final int TOP = 34;
    private static final int ARCH_FAR = 8;
    private static final int ARCH_NEAR = 5;
    private static final int ARCH_UP = 4;
    private static final int BEAM = 8;
    private static final int CLIMB = 5;
    private static final int DEEP = 4;
    private static final int HALF = 6;
    private static final int HALL = 4;
    private static final int MOUTH = 3;
    private static final int PULLS = 3;
    private static final int STUB = 1;

    private Belfry() {}

    static BlockPos shard(Frame town) {
        return town.at(0, TOP + 1, 0);
    }

    static Vec3 bell(Frame town) {
        return Vec3.atBottomCenterOf(town.at(0, TOP + MOUTH, 0));
    }

    static Vec3 buried(Frame town) {
        return Vec3.atBottomCenterOf(town.at(1, 1, 0));
    }

    static List<BlockPos> spilled(Frame town) {
        return List.of(town.at(0, TOP, 0), town.at(1, TOP, 0), town.at(0, TOP, 1), town.at(1, TOP, 1), town.at(-1, TOP, 0), town.at(0, TOP, -1), town.at(2, TOP, 1), town.at(-1, TOP, -1));
    }

    static BlockPos rope(Frame town) {
        return town.at(0, 2, 0);
    }

    static BlockPos hall(Frame town) {
        return town.at(0, 1, 2);
    }

    static boolean up(Frame town, Vec3 at) {
        Vec3 off = at.subtract(Vec3.atCenterOf(town.origin()));
        return Math.abs(off.x) <= EDGE + 1 && Math.abs(off.z) <= EDGE + 1 && at.y >= town.origin().getY() + TOP && at.y < town.origin().getY() + TOP + BEAM + 2;
    }

    static BlockPos arch(Frame town, int arch) {
        int right = (arch & 1) == 0 ? ARCH_FAR - 1 : 1 - ARCH_FAR;
        int out = (arch & 2) == 0 ? ARCH_FAR - 1 : 1 - ARCH_FAR;
        return town.at(right, TOP + 1, out);
    }

    static Vec3 perch(Frame town, Direction side) {
        return Vec3.atBottomCenterOf(town.origin().above(TOP + 1).relative(side, EDGE));
    }

    static void raise(Sketch sketch, Frame town, BurnedTown state, boolean dugOut) {
        walls(sketch, town);
        platform(sketch, town);
        for (int arch = 0; arch < ARCHES; arch++) {
            if (state.broken(arch)) {
                stumps(sketch, town, arch);
            } else {
                vault(sketch, town, arch);
            }
        }
        gallows(sketch, town);
        if (dugOut) {
            stairs(sketch, town);
            shaft(sketch, town, state.fallen());
        } else {
            rubble(sketch, town);
        }
    }

    private static void walls(Sketch sketch, Frame town) {
        for (int right = -HALF - 1; right <= HALF + 1; right++) {
            for (int out = -HALF - 1; out <= HALF + 1; out++) {
                int far = Math.max(Math.abs(right), Math.abs(out));
                int near = Math.min(Math.abs(right), Math.abs(out));
                boolean buttress = far == HALF + 1 && near >= HALF - 1;
                if (far == HALF + 1 && !buttress) {
                    continue;
                }
                for (int up = -DEEP; up <= TOP; up++) {
                    BlockPos at = town.at(right, up, out);
                    boolean wall = far > HALL;
                    boolean window = wall && near <= 1 && up > 6 && up % 10 >= 6 && up % 10 <= 9 - near && far <= HALF;
                    boolean gate = wall && out > 0 && Math.abs(out) == far && Math.abs(right) <= 1 && up >= 1 && up <= 5 - Math.abs(right);
                    if (buttress) {
                        if (up <= TOP - 5) {
                            sketch.set(at, up == TOP - 5 ? Soot.slab(Soot.stone(at, 4)) : Soot.stone(at, up / 4));
                        }
                    } else if (wall) {
                        sketch.set(at, window || gate ? Blocks.AIR : Soot.stone(at, up / 4));
                    } else {
                        sketch.set(at, up >= 1 && up < TOP ? Blocks.AIR : Soot.stone(at, 0));
                    }
                }
            }
        }
        for (int band : new int[] {5, 15, 25}) {
            for (Direction way : Direction.Plane.HORIZONTAL) {
                for (int across = -HALF + 2; across <= HALF - 2; across++) {
                    BlockPos at = town.origin().above(band).relative(way, HALF + 1).relative(way.getClockWise(), across);
                    sketch.set(at, Soot.under(Soot.step(Soot.stone(at, band / 4)), way.getOpposite()));
                }
            }
        }
    }

    private static void platform(Sketch sketch, Frame town) {
        for (int right = -EDGE; right <= EDGE; right++) {
            for (int out = -EDGE; out <= EDGE; out++) {
                int far = Math.max(Math.abs(right), Math.abs(out));
                int near = Math.min(Math.abs(right), Math.abs(out));
                if (near == EDGE) {
                    continue;
                }
                BlockPos at = town.at(right, TOP, out);
                sketch.set(at, Soot.stone(at, 6));
                Direction way = Math.abs(right) >= Math.abs(out) ? right > 0 ? town.right() : town.left() : out > 0 ? town.front() : town.back();
                if (far == EDGE - 1) {
                    sketch.set(at.below(), Soot.under(Blocks.DEEPSLATE_BRICK_STAIRS, way.getOpposite()));
                } else if (far == EDGE - 2) {
                    sketch.set(at.below(), Soot.stone(at.below(), 5));
                    sketch.set(at.below(2), Soot.under(Blocks.DEEPSLATE_BRICK_STAIRS, way.getOpposite()));
                }
                if (far == EDGE && near > 3) {
                    int kind = Works.mix(at, 5);
                    sketch.set(at.above(), kind == 0 ? Soot.slab(Soot.stone(at, 5)) : kind == 1 ? Blocks.AIR : Blocks.DEEPSLATE_BRICK_WALL);
                }
            }
        }
    }

    private interface Spot {
        void at(BlockPos at, int right, int out);
    }

    private static void corner(Frame town, int arch, Spot spot) {
        int rightward = (arch & 1) == 0 ? 1 : -1;
        int outward = (arch & 2) == 0 ? 1 : -1;
        for (int right = ARCH_NEAR; right <= ARCH_FAR; right++) {
            for (int out = ARCH_NEAR; out <= ARCH_FAR; out++) {
                spot.at(town.at(rightward * right, TOP, outward * out), right, out);
            }
        }
    }

    private static boolean post(int right, int out) {
        return (right == ARCH_NEAR || right == ARCH_FAR) && (out == ARCH_NEAR || out == ARCH_FAR);
    }

    static void vault(Sketch sketch, Frame town, int arch) {
        Direction right = (arch & 1) == 0 ? town.right() : town.left();
        corner(town, arch, (floor, aside, out) -> {
            for (int up = 1; up <= ARCH_UP + 2; up++) {
                BlockPos at = floor.above(up);
                if (up < ARCH_UP) {
                    if (post(aside, out)) {
                        sketch.set(at, up == 1 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.STONE_BRICKS);
                    } else if (up == ARCH_UP - 1 && (out == ARCH_NEAR || out == ARCH_FAR)) {
                        sketch.set(at, Soot.under(Blocks.STONE_BRICK_STAIRS, aside == ARCH_NEAR + 1 ? right.getOpposite() : right));
                    } else {
                        sketch.set(at, Blocks.AIR);
                    }
                } else if (up == ARCH_UP) {
                    sketch.set(at, Soot.stone(at, 3));
                } else if (up == ARCH_UP + 1 && !post(aside, out)) {
                    sketch.set(at, Soot.slab(Soot.stone(at, 4)));
                }
            }
        });
    }

    static List<BlockPos> stones(Frame town, int arch) {
        List<BlockPos> stones = new ArrayList<>();
        corner(town, arch, (floor, right, out) -> {
            for (int up = 1; up <= ARCH_UP + 1; up++) {
                if (up > STUB || !post(right, out)) {
                    stones.add(floor.above(up));
                }
            }
        });
        return stones;
    }

    private static void stumps(Sketch sketch, Frame town, int arch) {
        corner(town, arch, (floor, right, out) -> {
            for (int up = 1; up <= ARCH_UP + 1; up++) {
                sketch.set(floor.above(up), post(right, out) && up <= STUB ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.AIR);
            }
        });
    }

    private static void gallows(Sketch sketch, Frame town) {
        for (int flank : new int[] {-3, 3}) {
            for (int up = 1; up < BEAM; up++) {
                sketch.set(town.at(flank, TOP + up, 0), Blocks.STRIPPED_DARK_OAK_LOG);
            }
        }
        for (int right = -5; right <= 4; right++) {
            sketch.set(town.at(right, TOP + BEAM, 0), Soot.beam(Blocks.STRIPPED_DARK_OAK_LOG, town.right().getAxis()));
        }
        for (int out = -3; out <= 2; out++) {
            if (out != 0) {
                sketch.set(town.at(-3, TOP + BEAM, out), Soot.beam(Blocks.STRIPPED_DARK_OAK_LOG, town.front().getAxis()));
            }
        }
    }

    private static void shaft(Sketch sketch, Frame town, boolean fallen) {
        for (int up = 2; up <= TOP + 2; up++) {
            BlockPos at = town.at(0, up, 0);
            if (fallen && (up > TOP || up < 2 + PULLS)) {
                sketch.set(at, Blocks.AIR);
            } else {
                sketch.set(at, up < 2 + PULLS ? Things.TAUT_ROPE.get().defaultBlockState() : Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y));
            }
        }
        sketch.set(town.at(0, TOP + BEAM - 1, 0), Blocks.CHAIN);
        if (fallen) {
            spilled(town).forEach(bronze -> sketch.set(bronze, Blocks.WAXED_EXPOSED_COPPER));
        }
    }

    private record Side(int right, int out, int stepRight, int stepOut) {}

    private static void stairs(Sketch sketch, Frame town) {
        List<Side> sides = List.of(new Side(1, 1, 0, -1), new Side(1, -1, -1, 0), new Side(-1, -1, 0, 1), new Side(-1, 1, 1, 0));
        int up = 0;
        for (int turn = 0; up < TOP; turn++) {
            Side side = sides.get(turn % sides.size());
            landing(sketch, town, side, up);
            Direction way = side.stepRight() > 0 ? town.right() : side.stepRight() < 0 ? town.left() : side.stepOut() > 0 ? town.front() : town.back();
            for (int step = 1; step <= CLIMB && up < TOP; step++) {
                up++;
                for (int inner = 0; inner < 2; inner++) {
                    int right = side.stepRight() == 0 ? side.right() * (HALL - inner) : side.right() * (HALL - 1) + side.stepRight() * step;
                    int out = side.stepOut() == 0 ? side.out() * (HALL - inner) : side.out() * (HALL - 1) + side.stepOut() * step;
                    BlockPos at = town.at(right, up, out);
                    boolean mended = Soot.noise(at, 0.4) > 0.15;
                    Block tread = mended ? Blocks.OAK_STAIRS : Blocks.STONE_BRICK_STAIRS;
                    sketch.set(at, Sketch.stairs(tread, way));
                    if (up > 1) {
                        sketch.set(at.below(), Soot.under(tread, way.getOpposite()));
                    }
                    for (int over = 1; over <= 3 && up + over <= TOP; over++) {
                        sketch.set(at.above(over), Blocks.AIR);
                    }
                }
            }
        }
    }

    private static void landing(Sketch sketch, Frame town, Side side, int up) {
        if (up == 0) {
            for (int flank : new int[] {-1, 1}) {
                sketch.set(town.at(flank * HALL, 1, flank < 0 ? HALL : -HALL), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            return;
        }
        for (int aside = HALL - 1; aside <= HALL; aside++) {
            for (int out = HALL - 1; out <= HALL; out++) {
                BlockPos at = town.at(side.right() * aside, up, side.out() * out);
                sketch.set(at, Soot.noise(at, 0.4) > 0.15 ? Blocks.OAK_PLANKS : Soot.stone(at, 1));
            }
        }
        sketch.set(town.at(side.right() * HALL, up + 1, side.out() * HALL), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
    }

    private static void rubble(Sketch sketch, Frame town) {
        for (int right = -HALL; right <= HALL; right++) {
            for (int out = -HALL; out <= HALF + 4; out++) {
                if (out > HALL && Math.abs(right) > 2) {
                    continue;
                }
                BlockPos foot = town.at(right, 0, out);
                double high = out > HALL ? 2.5 - (out - HALL) * 0.35 : 4.5 - Math.hypot(right, out) * 0.3 + Soot.noise(foot, 0.7) * 1.6;
                for (int up = 1; up <= high; up++) {
                    BlockPos at = foot.above(up);
                    if (right == 1 && out == 0 && up > 2) {
                        continue;
                    }
                    sketch.set(at, Works.mix(at, 7) == 0 ? Soot.beam(Blocks.STRIPPED_DARK_OAK_LOG, town.right().getAxis()) : Works.mix(at, 5) == 0 ? Blocks.GRAVEL.defaultBlockState() : Soot.stone(at, 4).defaultBlockState());
                }
            }
        }
    }
}
