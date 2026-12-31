package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

final class Temple {
    static final int DEEP = 6;
    static final int DOOR_ALONG = -8;
    static final int PIT = 13;
    static final int PIT_FROM = 10;
    static final int PIT_TO = -13;
    static final int LAST_PIT_FROM = 1;
    static final int LAST_PIT_TO = -4;
    static final int STONE_ALONG = -6;
    static final int[] STONES = {19, 28};
    private static final int BEAM = 9;
    private static final int BEYOND = 10;
    private static final int CLIMB_FROM = -10;
    private static final int CLIMB_TO = -14;
    private static final int FOOTING = 24;
    private static final int GIANT = 14;
    private static final int GIANT_HALF = 6;
    private static final int HEAD = 7;
    private static final int PILLARS = 8;
    private static final int PLAZA_HALF = 28;
    private static final int TALLEST = 56;
    private static final int THROAT = 5;
    private static final List<Block> BANNERS = List.of(Blocks.YELLOW_WALL_BANNER, Blocks.CYAN_WALL_BANNER, Blocks.ORANGE_WALL_BANNER, Blocks.WHITE_WALL_BANNER);
    private static final List<Block> FACE = List.of(Blocks.OXIDIZED_COPPER, Blocks.OXIDIZED_COPPER, Blocks.OXIDIZED_CUT_COPPER);
    private static final List<Block> FLOOR = List.of(Blocks.WHITE_TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.WHITE_TERRACOTTA);
    private static final List<Block> PAINT = List.of(Blocks.RED_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.TERRACOTTA, Blocks.RED_TERRACOTTA);
    private static final Block TRIM = Blocks.OXIDIZED_CUT_COPPER;
    private static final Block CROWN = Blocks.YELLOW_TERRACOTTA;
    private static final Block STEP = Blocks.SANDSTONE_STAIRS;

    private final Grounds grounds;
    private final Sketch sketch = new Sketch();

    private Temple(Grounds grounds) {
        this.grounds = grounds;
    }

    static Sketch plan(ServerLevel level, Grounds grounds) {
        Temple temple = new Temple(grounds);
        temple.land(level);
        temple.masses();
        temple.outerWall();
        for (int room = 0; room < Grounds.ROOMS; room++) {
            temple.partitions(room);
        }
        temple.slabs(0);
        temple.heads();
        temple.pit(2, PIT_FROM, PIT_TO, PIT);
        temple.lastRoom();
        temple.cage();
        temple.top();
        temple.giant(Grounds.DOOR, true);
        temple.giant(-Grounds.DOOR, false);
        temple.plaza();
        temple.lights();
        return temple.sketch;
    }

    private static Block pick(List<Block> kinds, BlockPos at) {
        double wave = Math.sin(at.getX() * 0.53 + at.getY() * 0.31) + Math.sin(at.getZ() * 0.47 - at.getY() * 0.41) + (Works.mix(at, 100) - 50) / 60.0;
        return kinds.get(Mth.clamp((int) ((wave + 2.4) / 4.8 * kinds.size()), 0, kinds.size() - 1));
    }

    private void paint(BlockPos at) {
        sketch.set(at, pick(PAINT, at));
    }

    private static int beyond(int x, int out) {
        int square = Math.max(Math.abs(x), Math.abs(out)) - Grounds.EDGE - 2;
        int plaza = Math.max(Math.abs(x) - PLAZA_HALF, Math.max(out - Grounds.EDGE - Grounds.PLAZA, -out));
        return Math.max(0, Math.min(square, plaza));
    }

    private void land(ServerLevel level) {
        Frame front = grounds.side(0);
        int half = Grounds.EDGE + BEYOND;
        for (int x = -half; x <= half; x++) {
            for (int out = -half; out <= Grounds.EDGE + Grounds.PLAZA + BEYOND; out++) {
                int beyond = beyond(x, out);
                if (beyond > BEYOND) {
                    continue;
                }
                BlockPos column = front.at(x, 0, out);
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                boolean inside = Math.max(Math.abs(x), Math.abs(out)) <= Grounds.EDGE;
                int target = Mth.clamp(ground.getY(), column.getY() - beyond, column.getY() + beyond);
                BlockState top = level.getBlockState(ground);
                int highest = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()), target + TALLEST);
                for (int y = highest; y > target; y--) {
                    BlockPos at = column.atY(y);
                    if (!level.isEmptyBlock(at) && (y <= ground.getY() || beyond < BEYOND / 2 || Works.woody(level.getBlockState(at)) && beyond < BEYOND - Works.mix(at, BEYOND / 2))) {
                        sketch.set(at, Blocks.AIR);
                    }
                }
                for (int y = target; y > ground.getY() && y > target - FOOTING; y--) {
                    sketch.set(column.atY(y), inside ? pick(PAINT, column.atY(y)) : Blocks.DIRT);
                }
                if (!inside && (target != ground.getY() || top.is(Blocks.STONE) || !top.getFluidState().isEmpty())) {
                    sketch.set(column.atY(target), trodden(column.atY(target), out));
                }
            }
        }
    }

    private static Block trodden(BlockPos at, int out) {
        double worn = Math.sin(at.getX() * 0.31) + Math.sin(at.getZ() * 0.37 + at.getX() * 0.11) + Works.mix(at, 100) / 125.0;
        return out > Grounds.EDGE && worn > 1.5 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
    }

    private void masses() {
        for (int room = 0; room < Grounds.ROOMS; room++) {
            Frame side = grounds.side(room);
            for (int along = -Grounds.LANE; along <= Grounds.LANE; along++) {
                for (int out = 0; out <= Grounds.LANE; out++) {
                    boolean stands = out <= Grounds.FOOT;
                    if (stands ? Math.abs(along) > out || along == -out && out > 0 : along < -Grounds.FOOT) {
                        continue;
                    }
                    int height = out <= Grounds.TERRACE ? Grounds.TOP : stands ? Grounds.seat(room, out) : lane(room, along);
                    for (int y = 0; y < height; y++) {
                        paint(side.at(along, y, out));
                    }
                    BlockPos head = side.at(along, height, out);
                    boolean corner = Math.abs(along) == out;
                    if (!stands || out < Grounds.TERRACE) {
                        sketch.set(head, pick(FLOOR, head));
                    } else if (out > Grounds.TERRACE && !corner && Grounds.seat(room, out + 1) < height) {
                        sketch.set(head, Sketch.stairs(STEP, side.back()));
                    } else {
                        sketch.set(head, corner || out == Grounds.TERRACE ? TRIM : pick(PAINT, head));
                    }
                }
            }
            for (int across = Grounds.FOOT + 1; across <= Grounds.LANE; across++) {
                if (room > 0) {
                    sketch.set(side.at(20, Grounds.landing(room) + 1, across), Sketch.stairs(STEP, side.left()));
                    sketch.set(side.at(19, Grounds.floor(room), across), Sketch.stairs(STEP, side.left()));
                }
            }
        }
    }

    private static int lane(int room, int along) {
        int before = Grounds.landing(room);
        return along > 20 ? before : along == 20 ? Math.min(before + 1, Grounds.floor(room)) : Grounds.floor(room);
    }

    private void partitions(int room) {
        Frame side = grounds.side(room);
        int floor = Grounds.floor(room);
        for (int end : new int[] {-Grounds.FOOT, Grounds.FOOT}) {
            for (int out = Grounds.FOOT + 1; out <= Grounds.LANE; out++) {
                for (int y = 1; y <= Grounds.WALL; y++) {
                    BlockPos at = side.at(end, floor + y, out);
                    int off = out > Grounds.DOOR ? out - Grounds.DOOR - 1 : Grounds.DOOR - out;
                    if (off <= 1 && y <= 4) {
                        sketch.set(at, Blocks.AIR);
                    } else if (off == 2 || y == Grounds.WALL) {
                        sketch.set(at, TRIM);
                    } else {
                        sketch.set(at, y == 3 ? stripe(out) : pick(PAINT, at));
                    }
                }
            }
            for (int out : new int[] {Grounds.DOOR - 2, Grounds.DOOR + 3}) {
                sketch.set(side.at(end, floor + Grounds.WALL + 1, out), Blocks.CAMPFIRE);
            }
        }
    }

    private static Block stripe(int along) {
        return Math.floorMod(along, 4) == 0 ? CROWN : Math.floorMod(along, 4) == 2 ? TRIM : Blocks.WHITE_TERRACOTTA;
    }

    private void slabs(int room) {
        Frame side = grounds.side(room);
        int floor = Grounds.floor(room);
        int rows = Slabs.rows(room);
        for (int row = 0; row <= rows; row++) {
            for (int each = 0; each < 3; each++) {
                int along = Grounds.HALF - row * 3 - each;
                if (along < -Grounds.HALF) {
                    continue;
                }
                for (int out = Grounds.FOOT + 1; out <= Grounds.LANE; out++) {
                    boolean pale = (out - Grounds.FOOT - 1) / 3 % 2 == row % 2;
                    sketch.set(side.at(along, floor, out), pale ? Blocks.SMOOTH_SANDSTONE : Blocks.WHITE_TERRACOTTA);
                    if (row > 0 && row < rows) {
                        hollow(side.at(along, floor, out), DEEP);
                    }
                }
            }
        }
    }

    private void hollow(BlockPos top, int deep) {
        for (int down = 1; down <= deep; down++) {
            sketch.set(top.below(down), down == deep ? Blocks.MUD : Blocks.AIR);
        }
    }

    static BlockPos eye(Grounds grounds, int room, int along, int side) {
        return grounds.side(room).at(along + side, Grounds.floor(room) + 4, Grounds.LANE + 1);
    }

    static List<Integer> heads(int room) {
        return room == 1 ? List.of(11, 0, -11) : room == Slabs.LAST ? List.of(11, 4) : List.of();
    }

    static List<BlockPos> eyes(Grounds grounds, int room) {
        return heads(room).stream().flatMap(along -> Stream.of(eye(grounds, room, along, -1), eye(grounds, room, along, 1))).toList();
    }

    static BlockState lid(boolean open) {
        return open ? Blocks.SHROOMLIGHT.defaultBlockState() : Blocks.OXIDIZED_COPPER.defaultBlockState();
    }

    private void heads() {
        for (int room = 0; room < Grounds.ROOMS; room++) {
            for (int along : heads(room)) {
                head(room, along);
            }
            eyes(grounds, room).forEach(at -> sketch.set(at, lid(false)));
        }
    }

    private void head(int room, int along) {
        Frame side = grounds.side(room);
        int floor = Grounds.floor(room);
        for (int across = -2; across <= 2; across++) {
            for (int row = 1; row <= HEAD; row++) {
                BlockPos at = side.at(along + across, floor + row, Grounds.LANE + 1);
                sketch.set(at, row >= HEAD - 1 ? row == HEAD ? CROWN : TRIM : pick(FACE, at));
                if (row >= HEAD - 1) {
                    sketch.set(side.at(along + across, floor + row, Grounds.EDGE), row == HEAD ? CROWN : TRIM);
                }
                boolean proud = row == 5 || across == 0 && (row == 3 || row == 4) || row == 1 || row == 2 && Math.abs(across) == 2;
                if (proud) {
                    BlockPos out = side.at(along + across, floor + row, Grounds.LANE);
                    sketch.set(out, row == 5 ? Blocks.RED_TERRACOTTA : pick(FACE, out));
                }
                if (row == 2 && Math.abs(across) < 2) {
                    sketch.set(at, Blocks.COAL_BLOCK);
                }
            }
        }
    }

    private void pit(int room, int from, int to, int deep) {
        Frame side = grounds.side(room);
        int floor = Grounds.floor(room);
        for (int along = to - 1; along <= from + 1; along++) {
            for (int out = Grounds.FOOT; out <= Grounds.LANE + 1; out++) {
                boolean rim = along == to - 1 || along == from + 1;
                boolean wall = rim || out == Grounds.FOOT || out == Grounds.LANE + 1;
                for (int down = rim ? 0 : wall ? 1 : 0; down <= deep; down++) {
                    BlockPos at = side.at(along, floor - down, out);
                    if (wall) {
                        sketch.set(at, down == 0 ? TRIM : down % 4 == 2 ? stripe(along + out) : pick(PAINT, at));
                    } else {
                        sketch.set(at, down == deep ? Blocks.MUD : down == deep - 1 ? Blocks.WATER : Blocks.AIR);
                    }
                }
            }
        }
        for (Integer along : rings(room, false)) {
            beam(room, along);
        }
    }

    static List<Integer> rings(int room, boolean helped) {
        if (room == Slabs.LAST) {
            return List.of(-1);
        }
        return room != 2 ? List.of() : helped ? List.of(14, 7, 3, 0, -3, -7, -11) : List.of(14, 7, 0, -7);
    }

    static BlockPos ring(Grounds grounds, int room, int along) {
        return grounds.side(room).at(along, Grounds.floor(room) + BEAM - 2, Grounds.DOOR);
    }

    static Sketch moreRings(Grounds grounds, int room) {
        Temple temple = new Temple(grounds);
        rings(room, true).stream().filter(along -> !rings(room, false).contains(along)).forEach(along -> temple.beam(room, along));
        return temple.sketch;
    }

    static Sketch bridge(Grounds grounds, int room) {
        Temple temple = new Temple(grounds);
        int from = room == Slabs.LAST ? LAST_PIT_FROM : PIT_FROM;
        int to = room == Slabs.LAST ? LAST_PIT_TO : PIT_TO;
        for (int along = to; along <= from; along++) {
            temple.sketch.set(grounds.side(room).at(along, Grounds.floor(room), Grounds.DOOR + 3), Blocks.JUNGLE_PLANKS);
        }
        return temple.sketch;
    }

    private void beam(int room, int along) {
        Frame side = grounds.side(room);
        int high = Grounds.floor(room) + BEAM;
        BlockState log = Blocks.STRIPPED_JUNGLE_LOG.defaultBlockState();
        for (int out = Grounds.FOOT - 1; out <= Grounds.EDGE; out++) {
            sketch.set(side.at(along, high, out), log.setValue(RotatedPillarBlock.AXIS, side.front().getAxis()));
        }
        for (int y = Grounds.floor(room) + Grounds.WALL + 1; y < high; y++) {
            sketch.set(side.at(along, y, Grounds.EDGE), log);
        }
        for (int y = Grounds.seat(room, Grounds.FOOT - 1) + 1; y < high; y++) {
            sketch.set(side.at(along, y, Grounds.FOOT - 1), log);
        }
        sketch.set(side.at(along, high - 1, Grounds.DOOR), Blocks.CHAIN);
        sketch.set(ring(grounds, room, along), Things.ROPE_RING.get().defaultBlockState().setValue(RopeRingBlock.FACING, side.left()));
        for (int out : new int[] {Grounds.FOOT + 2, Grounds.LANE - 1}) {
            sketch.set(side.at(along, high - 1, out), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }

    private void lastRoom() {
        int room = Slabs.LAST;
        slabs(room);
        pit(room, LAST_PIT_FROM, LAST_PIT_TO, DEEP);
        Frame side = grounds.side(room);
        int floor = Grounds.floor(room);
        for (int out = Grounds.FOOT + 1; out <= Grounds.LANE; out++) {
            for (int y = 1; y <= Grounds.WALL; y++) {
                BlockPos at = side.at(DOOR_ALONG, floor + y, out);
                sketch.set(at, y == Grounds.WALL ? TRIM : y == 3 ? stripe(out) : pick(PAINT, at));
            }
        }
        for (BlockPos at : door(grounds)) {
            sketch.set(at, Blocks.CHISELED_RED_SANDSTONE);
        }
        for (int out : STONES) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    sketch.set(side.at(STONE_ALONG + dz, floor, out + dx), TRIM);
                }
            }
            sketch.set(stone(grounds, out), Blocks.YELLOW_GLAZED_TERRACOTTA);
        }
        ramp(side, CLIMB_TO, CLIMB_FROM);
        ramp(grounds.side(1), -CLIMB_FROM, -CLIMB_TO);
    }

    private void ramp(Frame side, int from, int to) {
        int foot = Grounds.floor(Slabs.LAST);
        for (int out = Grounds.FOOT; out > Grounds.TERRACE; out--) {
            int height = foot + (int) Math.ceil((Grounds.FOOT + 1 - out) * (Grounds.TOP - foot) / (double) (Grounds.FOOT - Grounds.TERRACE));
            for (int along = from - 1; along <= to + 1; along++) {
                boolean rail = along == from - 1 || along == to + 1;
                for (int y = 1; y < height; y++) {
                    BlockPos at = side.at(along, y, out);
                    sketch.set(at, height - y == 2 ? stripe(out) : height - y == 4 ? TRIM : pick(PAINT, at));
                }
                for (int y = height + 1; y < height + 6; y++) {
                    sketch.set(side.at(along, y, out), Blocks.AIR);
                }
                sketch.set(side.at(along, height, out), rail ? TRIM.defaultBlockState() : Sketch.stairs(STEP, side.back()));
                if (rail) {
                    sketch.set(side.at(along, height + 1, out), out % 4 == 0 ? Blocks.LANTERN : Blocks.CUT_SANDSTONE_SLAB);
                }
            }
        }
    }

    static List<BlockPos> door(Grounds grounds) {
        List<BlockPos> door = new ArrayList<>();
        for (int out = Grounds.DOOR - 1; out <= Grounds.DOOR + 2; out++) {
            for (int y = 1; y <= 4; y++) {
                door.add(grounds.side(Slabs.LAST).at(DOOR_ALONG, Grounds.floor(Slabs.LAST) + y, out));
            }
        }
        return door;
    }

    static BlockPos stone(Grounds grounds, int out) {
        return grounds.side(Slabs.LAST).at(STONE_ALONG, Grounds.floor(Slabs.LAST), out);
    }

    static BlockPos cage(Grounds grounds) {
        return grounds.side(2).at(Grounds.LANE - 5, Grounds.landing(2) + 4, Grounds.DOOR);
    }

    static List<BlockPos> net(Grounds grounds) {
        return BlockPos.betweenClosedStream(cage(grounds).offset(-1, -1, -1), cage(grounds).offset(1, 1, 1)).map(BlockPos::immutable).filter(at -> {
            BlockPos off = at.subtract(cage(grounds));
            return off.getX() != 0 || off.getZ() != 0 || off.getY() == -1;
        }).toList();
    }

    private void cage() {
        Frame side = grounds.side(2);
        int high = Grounds.landing(2) + BEAM;
        for (int out = Grounds.FOOT; out <= Grounds.EDGE; out++) {
            sketch.set(side.at(Grounds.LANE - 5, high, out), Blocks.STRIPPED_JUNGLE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.front().getAxis()));
        }
        for (int y = 1; y < BEAM; y++) {
            sketch.set(side.at(Grounds.LANE - 5, Grounds.landing(2) + y, Grounds.FOOT), Blocks.STRIPPED_JUNGLE_LOG);
        }
        for (int y = cage(grounds).getY() + 2; y < grounds.base().getY() + high; y++) {
            sketch.set(cage(grounds).atY(y), Blocks.CHAIN);
            sketch.set(side.at(Grounds.LANE - 5, y - grounds.base().getY(), Grounds.DOOR - 2), Blocks.CHAIN);
            sketch.set(side.at(Grounds.LANE - 5, y - grounds.base().getY(), Grounds.DOOR + 2), Blocks.CHAIN);
        }
        for (int out : new int[] {Grounds.DOOR - 2, Grounds.DOOR + 2}) {
            sketch.set(side.at(Grounds.LANE - 5, Grounds.landing(2) + 5, out), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        for (BlockPos at : net(grounds)) {
            BlockPos off = at.subtract(cage(grounds));
            sketch.set(at, Things.SNARE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, off.getZ() == 0 && off.getX() != 0 ? Direction.EAST : Direction.NORTH));
        }
    }

    private void outerWall() {
        for (int room = 0; room < Grounds.ROOMS; room++) {
            Frame side = grounds.side(room);
            for (int along = -Grounds.LANE; along <= Grounds.EDGE; along++) {
                int floor = along > Grounds.FOOT + 2 ? Grounds.landing(room) : Grounds.floor(room);
                boolean pillar = Math.floorMod(along, PILLARS) == 0;
                for (int out = Grounds.LANE + 1; out <= Grounds.EDGE; out++) {
                    for (int y = 1; y <= floor + Grounds.WALL; y++) {
                        BlockPos at = side.at(along, y, out);
                        if (y == floor + Grounds.WALL || y == floor) {
                            sketch.set(at, TRIM);
                        } else if (y == floor + 3) {
                            sketch.set(at, stripe(along));
                        } else {
                            paint(at);
                        }
                    }
                }
                foot(side, along, floor, pillar);
                sketch.set(side.at(along, floor + Grounds.WALL + 1, Grounds.EDGE), pillar ? TRIM : Blocks.CUT_SANDSTONE_SLAB);
                if (pillar) {
                    sketch.set(side.at(along, floor + Grounds.WALL + 2, Grounds.EDGE), Blocks.LANTERN);
                    sketch.set(side.at(along, floor + Grounds.WALL - 1, Grounds.EDGE + 2), BANNERS.get(Math.floorMod(along / PILLARS + room, BANNERS.size())).defaultBlockState().setValue(WallBannerBlock.FACING, side.front()));
                }
            }
        }
    }

    private void foot(Frame side, int along, int floor, boolean pillar) {
        for (int y = 0; y <= floor + Grounds.WALL; y++) {
            BlockPos at = side.at(along, y, Grounds.EDGE + 1);
            if (pillar) {
                sketch.set(at, y == floor || y == floor + Grounds.WALL ? TRIM : Blocks.WHITE_TERRACOTTA);
            } else if (y <= 2) {
                paint(at);
            } else if (y == 3) {
                sketch.set(at, Sketch.stairs(STEP, side.back()));
            }
        }
    }

    private void top() {
        Frame side = grounds.side(0);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                int middle = Math.max(Math.abs(x), Math.abs(z));
                for (int y = 1; y <= 4; y++) {
                    if (Math.abs(x) == 3 && Math.abs(z) == 3) {
                        sketch.set(side.at(x, Grounds.TOP + y, z), y == 4 || y == 1 ? TRIM : Blocks.WHITE_TERRACOTTA);
                    }
                }
                BlockPos roof = side.at(x, Grounds.TOP + 5, z);
                sketch.set(roof, middle == 4 ? Blocks.CUT_SANDSTONE_SLAB : middle == 3 ? stripe(x + z) : Blocks.RED_TERRACOTTA);
                if (middle <= 2) {
                    sketch.set(roof.above(), CROWN);
                }
                if (middle <= 1) {
                    sketch.set(roof.above(2), Blocks.RED_TERRACOTTA);
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int y = 8; y <= 11 - Math.abs(x) / 2; y++) {
                sketch.set(side.at(x, Grounds.TOP + y, 0), y == 9 && Math.abs(x) == 1 ? Blocks.SHROOMLIGHT : y % 2 == 0 ? CROWN : TRIM);
            }
        }
        sketch.set(grounds.shard().below(), TRIM);
        sketch.set(grounds.shard(), Things.JUNGLE_SHARD.get());
        for (int x : new int[] {-5, 5}) {
            for (int z : new int[] {-5, 5}) {
                sketch.set(side.at(x, Grounds.TOP + 1, z), TRIM);
                sketch.set(side.at(x, Grounds.TOP + 2, z), Blocks.CAMPFIRE);
            }
        }
    }

    private void giant(int middle, boolean eats) {
        Frame side = grounds.side(0);
        for (int across = -GIANT_HALF; across <= GIANT_HALF; across++) {
            for (int row = 1; row <= GIANT; row++) {
                int wide = Math.abs(across);
                BlockPos at = side.at(middle + across, row, Grounds.EDGE);
                int proud = proud(wide, row);
                for (int out = 0; out <= proud; out++) {
                    sketch.set(side.at(middle + across, row, Grounds.EDGE + out), feature(wide, row, at));
                }
                if (row >= 8 && row <= 9 && (wide == 2 || wide == 3)) {
                    sketch.set(side.at(middle + across, row, Grounds.EDGE + 1), wide == 2 ? Blocks.SHROOMLIGHT : Blocks.CALCITE);
                }
                if (row <= THROAT && wide <= 2) {
                    mouth(side, middle + across, row, wide, eats);
                }
            }
        }
        for (int across = -1; across <= 1; across++) {
            for (int out = Grounds.LANE; out <= Grounds.EDGE + (eats ? 6 : 4); out++) {
                sketch.set(side.at(middle + across, eats ? out <= Grounds.EDGE ? Grounds.floor(0) : 0 : 2, out), Blocks.RED_WOOL);
            }
        }
        if (eats) {
            for (int across = -2; across <= 2; across++) {
                sketch.set(side.at(middle + across, 1, Grounds.EDGE + 1), Sketch.stairs(STEP, side.back()));
            }
        }
    }

    private static int proud(int wide, int row) {
        return switch (row) {
            case 12, 13, 14 -> wide <= GIANT_HALF - (row - 12) ? 3 : 0;
            case 11 -> wide <= 5 ? 2 : 0;
            case 10 -> wide <= 5 ? 3 : 0;
            case 8, 9 -> wide == 0 ? 3 : wide == 1 ? 2 : wide <= 3 ? 1 : wide <= 5 ? 2 : 10 - row;
            case 7 -> wide <= 1 ? 4 : 2;
            case 6 -> wide <= 4 ? 3 : wide == 5 ? 2 : 1;
            default -> wide <= 2 ? 0 : wide <= 4 ? 3 : wide == 5 ? 2 : 0;
        };
    }

    private static Block feature(int wide, int row, BlockPos at) {
        return switch (row) {
            case 12, 14 -> CROWN;
            case 13 -> wide % 2 == 0 ? TRIM : Blocks.WHITE_TERRACOTTA;
            case 10 -> Blocks.RED_TERRACOTTA;
            case 6 -> wide <= 3 ? Blocks.RED_TERRACOTTA : pick(FACE, at);
            case 1, 2, 3, 4, 5 -> wide == 3 ? Blocks.RED_TERRACOTTA : pick(FACE, at);
            default -> pick(FACE, at);
        };
    }

    private void mouth(Frame side, int along, int row, int wide, boolean eats) {
        int sill = eats ? 2 : 3;
        for (int out = eats ? Grounds.LANE + 1 : Grounds.EDGE - 1; out <= Grounds.EDGE + 2; out++) {
            BlockPos at = side.at(along, row, out);
            sketch.set(at, row < sill ? pick(FACE, at) : Blocks.AIR);
        }
        if (!eats) {
            sketch.set(side.at(along, row, Grounds.EDGE - 1), Blocks.COAL_BLOCK);
        }
        if (row == THROAT && wide != 0) {
            sketch.set(side.at(along, row, Grounds.EDGE + 2), Blocks.CALCITE);
        }
    }

    private void plaza() {
        Frame front = grounds.side(0);
        for (int across = -5; across <= 5; across++) {
            for (int out = Grounds.EDGE + 5; out <= Grounds.EDGE + 14; out++) {
                double off = Math.hypot(across / 5.0, (out - Grounds.EDGE - 9.5) / 4.8);
                BlockPos at = front.at(across - Grounds.DOOR, 0, out);
                if (off < 1) {
                    sketch.set(at, off < 0.82 ? Blocks.MUD : Works.mix(at, 2) == 0 ? Blocks.PACKED_MUD : Blocks.COARSE_DIRT);
                }
            }
        }
        for (int out = Grounds.EDGE + 7; out <= Grounds.EDGE + Grounds.PLAZA; out++) {
            for (int across = -3; across <= 3; across++) {
                BlockPos at = front.at(Grounds.DOOR - (out - Grounds.EDGE - 7) + across, 0, out);
                if (Works.mix(at, 4) >= Math.abs(across)) {
                    sketch.set(at, Works.mix(at, 3) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH);
                }
            }
        }
        stall(front, -4, Grounds.EDGE + 5, Blocks.YELLOW_WOOL, List.of(Blocks.MELON, Blocks.CAKE, Blocks.PUMPKIN));
        stall(front, 6, Grounds.EDGE + 5, Blocks.CYAN_WOOL, List.of(Blocks.CAKE, Blocks.HONEYCOMB_BLOCK, Blocks.MELON));
        for (BlockPos fire : fires(grounds)) {
            sketch.set(fire, Blocks.CAMPFIRE);
        }
    }

    static List<BlockPos> fires(Grounds grounds) {
        return Stream.of(-10, 2, 14).map(across -> grounds.side(0).at(across - 4, 1, Grounds.EDGE + 14 + Math.floorMod(across, 3))).toList();
    }

    private void stall(Frame front, int across, int out, Block cloth, List<Block> goods) {
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 2; z++) {
                BlockPos at = front.at(across + x, 1, out + z);
                boolean post = Math.abs(x) == 2 && z != 1;
                if (post) {
                    for (int y = 0; y < 3; y++) {
                        sketch.set(at.above(y), Blocks.JUNGLE_FENCE);
                    }
                }
                sketch.set(at.above(3), Math.floorMod(x, 2) == 0 ? cloth : Blocks.WHITE_WOOL);
                if (z == 2 && !post) {
                    sketch.set(at, Blocks.JUNGLE_PLANKS);
                    sketch.set(at.above(), goods.get(x + 1));
                }
                if (z == 0 && x == 1) {
                    sketch.set(at, Blocks.BARREL);
                }
            }
        }
        sketch.set(front.at(across, 3, out + 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    static BlockPos drum(Grounds grounds, int room) {
        return grounds.side(room).at(0, Grounds.seat(room, 10) + 1, 10);
    }

    private void lights() {
        for (int room = 0; room < Grounds.ROOMS; room++) {
            Frame side = grounds.side(room);
            int aside = room == 0 ? 3 : 7;
            for (int along : new int[] {-aside, aside}) {
                if (room == Slabs.LAST && along < 0 || room == 1 && along > 0) {
                    continue;
                }
                BlockPos post = side.at(along, Grounds.seat(room, 12) + 1, 12);
                sketch.set(post, Blocks.JUNGLE_FENCE);
                sketch.set(post.above(), Blocks.JUNGLE_FENCE);
                sketch.set(post.above(2), Blocks.LANTERN);
            }
            for (int out = Grounds.TERRACE + 3; out < Grounds.FOOT; out += 4) {
                sketch.set(side.at(out, Grounds.seat(room, out) + 1, out), Blocks.LANTERN);
            }
            sketch.set(drum(grounds, room), Things.FESTIVAL_DRUM.get());
            sketch.set(drum(grounds, room).below(), TRIM);
        }
    }
}
