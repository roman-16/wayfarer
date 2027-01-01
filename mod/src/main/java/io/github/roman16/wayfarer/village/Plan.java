package io.github.roman16.wayfarer.village;

import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import io.github.roman16.wayfarer.village.Homes.Home;
import io.github.roman16.wayfarer.village.Homes.Look;
import io.github.roman16.wayfarer.village.Homes.Side;
import io.github.roman16.wayfarer.village.Homes.Trade;
import io.github.roman16.wayfarer.village.Village.Size;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Plan {
    static final int FIELD = 19;
    static final int FIELD_OUT = 66;
    static final int FIELD_REACH = 32;
    static final int REACH = 76;
    static final int ROAD_REACH = 40;
    static final int ROAD_MIDDLE = -78;
    static final int TOWER_TOP = 20;
    private static final double RING = 38;
    private static final double SQUARE = 9.6;
    private static final double THICK = 1.6;
    private static final int CART_OUT = -104;
    private static final int CLEARED = 26;
    private static final int FADES = 15;
    private static final int FIELD_FADES = 6;
    private static final int FLAT = 41;
    private static final int GATE = 2;
    private static final int OWN_FLAT = 11;
    private static final int OWN_OUT = 47;
    private static final int OWN_RIGHT = 9;
    private static final int[][] SQUARE_FIRES = {{-6, 2}, {6, -5}, {5, 7}, {-3, -7}};
    private static final int TOWER_HALF = 3;
    private static final int TOWER_OUT = -17;
    private static final int TOWER_RIGHT = 25;
    private static final int WALL_HIGH = 5;

    private static final List<Home> FIRST = List.of(
            new Home(-11, 21, Side.RIGHT, 3, 3, 1, false, Look.OAK, Trade.FARMER),
            new Home(11, 22, Side.LEFT, 3, 4, 1, true, Look.PLASTER, Trade.BAKER),
            new Home(-15, 6, Side.RIGHT, 4, 4, 2, false, Look.PLASTER, Trade.MAYOR),
            new Home(15, 8, Side.LEFT, 3, 3, 2, false, Look.BIRCH, Trade.SCRIBE),
            new Home(-15, -9, Side.RIGHT, 4, 3, 1, true, Look.SPRUCE, Trade.CARPENTER),
            new Home(15, -6, Side.LEFT, 4, 3, 1, true, Look.STONE, Trade.MASON),
            new Home(-11, -23, Side.RIGHT, 3, 4, 1, false, Look.MUD, Trade.SHEPHERD),
            new Home(11, -22, Side.LEFT, 3, 3, 1, false, Look.OAK, Trade.FLETCHER));
    private static final List<Home> WITH_WALL = List.of(
            new Home(-25, 18, Side.RIGHT, 3, 3, 2, true, Look.STONE, Trade.MASON),
            new Home(25, 20, Side.LEFT, 4, 3, 1, false, Look.MUD, Trade.SHEPHERD));
    private static final List<Home> WITH_MARKET = List.of(
            new Home(-28, -3, Side.RIGHT, 3, 4, 1, true, Look.BIRCH, Trade.BAKER),
            new Home(-24, -19, Side.FRONT, 3, 3, 1, false, Look.PLASTER, Trade.FLETCHER));

    private Plan() {}

    static List<Home> homes(Size size) {
        return switch (size) {
            case SMALL -> FIRST;
            case WALL -> List.of(FIRST, WITH_WALL).stream().flatMap(List::stream).toList();
            case MARKET, TOWER -> List.of(FIRST, WITH_WALL, WITH_MARKET).stream().flatMap(List::stream).toList();
        };
    }

    static int chimneys(Size size) {
        return homes(size).size() * Homes.CHIMNEYS + (size == Size.TOWER ? Homes.CHIMNEYS : 0);
    }

    static Home mayors() {
        return FIRST.get(2);
    }

    static BlockPos field(Frame village) {
        return village.at(FIELD_OUT, 0, 0);
    }

    static BlockPos road(Frame village) {
        return village.at(0, 0, ROAD_MIDDLE);
    }

    static Frame own(Frame village) {
        return new Frame(village.at(OWN_RIGHT, 0, OWN_OUT), village.left());
    }

    static BlockPos ownFire(Frame village) {
        return own(village).at(1, 1, 6);
    }

    static BlockPos gathering(Frame village) {
        return village.at(-4, 1, OWN_OUT + 2);
    }

    static BlockPos desk(Frame village) {
        return village.at(-4, 1, 6);
    }

    static Frame tower(Frame village) {
        return new Frame(village.at(TOWER_RIGHT, 0, TOWER_OUT), village.left());
    }

    static BlockPos gap(Frame village) {
        return tower(village).at(0, TOWER_TOP + 2, TOWER_HALF + 1);
    }

    static BlockPos stall(Frame village) {
        return village.at(6, 1, -5);
    }

    static BlockPos cart(ServerLevel level, Frame village) {
        BlockPos at = village.at(4, 0, CART_OUT);
        return Land.ground(level, at.getX(), at.getZ());
    }

    static boolean walled(Size size) {
        return size != Size.SMALL;
    }

    private static double share(double away, int flat, int fades) {
        return Mth.smoothstep(Math.clamp((away - flat) / fades, 0, 1));
    }

    private static boolean street(int right, int out) {
        double away = Math.hypot(right, out);
        boolean along = Math.abs(right + Math.sin(out * 0.17) * 1.1) < 2.1 && Math.abs(out) < OWN_OUT + 10;
        boolean across = Math.abs(out + Math.sin(right * 0.2) * 0.9) < 1.7 && right > 0 && right < FIELD_OUT - FIELD;
        return away < SQUARE || along || across;
    }

    private static boolean trodden(int right, int out) {
        if (street(right, out)) {
            return true;
        }
        for (Home home : homes(Size.TOWER)) {
            int[] step = switch (home.side()) {
                case BACK -> new int[] {home.right(), home.out() - home.deep() - 1, 0, -1};
                case FRONT -> new int[] {home.right(), home.out() + home.deep() + 1, 0, 1};
                case LEFT -> new int[] {home.right() - home.deep() - 1, home.out(), -1, 0};
                case RIGHT -> new int[] {home.right() + home.deep() + 1, home.out(), 1, 0};
            };
            int along = (right - step[0]) * step[2] + (out - step[1]) * step[3];
            int aside = Math.abs((right - step[0]) * step[3]) + Math.abs((out - step[1]) * step[2]);
            if (aside <= 1 && along >= 0 && along < 24 && !street(step[0] + step[2] * (along - 1), step[1] + step[3] * (along - 1)) && free(home, right, out)) {
                return true;
            }
        }
        return Math.abs(out - OWN_OUT) < 2 && right > 0 && right < OWN_RIGHT - 4;
    }

    private static boolean free(Home from, int right, int out) {
        return homes(Size.TOWER).stream().allMatch(home -> home == from || Math.max(Math.abs(home.right() - right), Math.abs(home.out() - out)) > home.reach());
    }

    private static Block path(BlockPos at) {
        return switch (Works.mix(at, 7)) {
            case 0 -> Blocks.GRAVEL;
            case 1 -> Blocks.COARSE_DIRT;
            case 2 -> Blocks.COBBLESTONE;
            default -> Blocks.DIRT_PATH;
        };
    }

    private static void level(ServerLevel level, Sketch sketch, BlockPos column, int height, BlockState top) {
        BlockPos was = Land.ground(level, column.getX(), column.getZ());
        for (int y = Math.max(was.getY(), height) + CLEARED; y > height; y--) {
            if (!level.isEmptyBlock(column.atY(y))) {
                sketch.set(column.atY(y), Blocks.AIR);
            }
        }
        for (int y = was.getY(); y < height; y++) {
            sketch.set(column.atY(y), Blocks.DIRT);
        }
        sketch.set(column.atY(height), top);
    }

    private static BlockState turf(ServerLevel level, BlockPos was) {
        BlockState state = level.getBlockState(was);
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) ? state : Blocks.GRASS_BLOCK.defaultBlockState();
    }

    static Sketch village(ServerLevel level, Frame village) {
        Sketch sketch = new Sketch();
        for (int right = -FLAT - FADES; right <= FLAT + FADES; right++) {
            for (int out = -FLAT - FADES; out <= OWN_OUT + OWN_FLAT + FADES; out++) {
                double share = Math.min(share(Math.hypot(right, out), FLAT, FADES), share(Math.hypot(right - OWN_RIGHT / 2.0, out - OWN_OUT - 2), OWN_FLAT, FADES));
                if (share >= 1) {
                    continue;
                }
                BlockPos column = village.at(right, 0, out);
                BlockPos was = Land.ground(level, column.getX(), column.getZ());
                int height = (int) Math.round(Mth.lerp(share, column.getY(), was.getY()));
                level(level, sketch, column, height, trodden(right, out) ? path(column).defaultBlockState() : turf(level, was));
                if (share == 0 && !trodden(right, out)) {
                    grown(sketch, column.atY(height + 1));
                }
            }
        }
        square(sketch, village, Size.SMALL);
        homes(Size.SMALL).forEach(home -> Homes.build(sketch, village, home));
        own(sketch, village);
        gardens(sketch, village);
        return sketch;
    }

    private static void grown(Sketch sketch, BlockPos at) {
        int kind = Works.mix(at, 17);
        if (kind < 4) {
            sketch.set(at, Blocks.SHORT_GRASS);
        } else if (kind == 5) {
            sketch.set(at, switch (Works.mix(new BlockPos(at.getX() / 4, 0, at.getZ() / 4), 4)) {
                case 0 -> Blocks.POPPY;
                case 1 -> Blocks.DANDELION;
                case 2 -> Blocks.AZURE_BLUET;
                default -> Blocks.OXEYE_DAISY;
            });
        }
    }

    private static void square(Sketch sketch, Frame village, Size size) {
        for (int right = -2; right <= 2; right++) {
            for (int out = -2; out <= 2; out++) {
                boolean rim = Math.max(Math.abs(right), Math.abs(out)) == 2;
                boolean corner = Math.abs(right) == 2 && Math.abs(out) == 2;
                sketch.set(village.at(right, 0, out), rim ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
                sketch.set(village.at(right, 1, out), rim ? corner ? Blocks.COBBLESTONE : Blocks.COBBLESTONE_WALL : Blocks.WATER);
                if (corner) {
                    sketch.set(village.at(right, 2, out), Blocks.SPRUCE_FENCE);
                    sketch.set(village.at(right, 3, out), Blocks.SPRUCE_FENCE);
                }
                int up = 4 + 2 - Math.max(Math.abs(right), Math.abs(out));
                sketch.set(village.at(right, up, out), corner || rim ? Blocks.SPRUCE_SLAB : Blocks.SPRUCE_PLANKS);
            }
        }
        sketch.set(village.at(0, 3, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        sketch.set(village.at(0, 4, 0), Blocks.SPRUCE_FENCE);
        sketch.set(village.at(0, 3, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        BlockPos desk = desk(village);
        sketch.set(desk, Blocks.CARTOGRAPHY_TABLE);
        sketch.set(desk.relative(village.right()), Blocks.SPRUCE_FENCE);
        sketch.set(desk.relative(village.right()).above(), Blocks.LANTERN);
        sketch.set(desk.relative(village.left()), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        for (int[] bench : new int[][] {{-7, 2}, {7, 3}, {-6, -6}}) {
            Direction looks = bench[0] < 0 ? village.right() : village.left();
            sketch.set(village.at(bench[0], 1, bench[1]), Sketch.stairs(Blocks.SPRUCE_STAIRS, looks.getOpposite()));
            sketch.set(village.at(bench[0], 1, bench[1] + 1), Sketch.stairs(Blocks.SPRUCE_STAIRS, looks.getOpposite()));
        }
        if (size.ordinal() >= Size.MARKET.ordinal()) {
            market(sketch, village);
        }
    }

    private static void gardens(Sketch sketch, Frame village) {
        oak(sketch, village.at(-22, 0, 9), 6);
        oak(sketch, village.at(21, 0, -14), 5);
        oak(sketch, village.at(-5, 0, 31), 5);
        oak(sketch, village.at(20, 0, 30), 6);
        oak(sketch, village.at(-19, 0, 30), 5);
        oak(sketch, village.at(-20, 0, -31), 6);
        for (int right = -33; right <= -28; right++) {
            for (int out = 2; out <= 8; out++) {
                boolean rim = right == -33 || right == -28 || out == 2 || out == 8;
                BlockPos at = village.at(right, 0, out);
                if (rim) {
                    sketch.set(at.above(), right == -28 && out == 5 ? Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, village.right()) : Blocks.SPRUCE_FENCE.defaultBlockState());
                } else {
                    sketch.set(at, out == 5 ? Blocks.WATER.defaultBlockState() : Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
                    sketch.set(at.above(), out == 5 ? Blocks.AIR : out < 5 ? Blocks.CARROTS : Blocks.POTATOES);
                }
            }
        }
        for (int[] bale : new int[][] {{-17, 21}, {-17, 22}, {18, 27}, {20, -24}}) {
            sketch.set(village.at(bale[0], 1, bale[1]), Blocks.HAY_BLOCK);
        }
        for (int out = -29; out <= 29; out += 14) {
            for (int flank : new int[] {-1, 1}) {
                sketch.set(village.at(flank * 4, 1, out), Blocks.COBBLESTONE_WALL);
                sketch.set(village.at(flank * 4, 2, out), Blocks.SPRUCE_FENCE);
                sketch.set(village.at(flank * 4, 3, out), Blocks.LANTERN);
            }
        }
    }

    private static void oak(Sketch sketch, BlockPos foot, int tall) {
        sketch.set(foot, Blocks.DIRT);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int up = tall - 2; up <= tall + 1; up++) {
                    double wide = up >= tall ? 1.5 : 2.5;
                    BlockPos at = foot.offset(dx, up, dz);
                    if (Math.hypot(dx, dz) <= wide && !(Math.abs(dx) == 2 && Math.abs(dz) == 2)) {
                        sketch.set(at, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                    }
                }
            }
        }
        for (int up = 1; up <= tall; up++) {
            sketch.set(foot.above(up), Blocks.OAK_LOG);
        }
    }

    private static void own(Sketch sketch, Frame village) {
        Frame frame = own(village);
        for (int right = -3; right <= 3; right++) {
            for (int out = 4; out <= 8; out++) {
                if (Math.hypot(right - 1, out - 6) < 2.6 || right == 0) {
                    sketch.set(frame.at(right, 0, out), path(frame.at(right, 0, out)));
                    sketch.set(frame.at(right, 1, out), Blocks.AIR);
                }
            }
        }
        for (int right = -3; right <= 3; right++) {
            for (int out = -3; out <= 3; out++) {
                boolean wall = Math.abs(right) == 3 || Math.abs(out) == 3;
                boolean corner = Math.abs(right) == 3 && Math.abs(out) == 3;
                for (int down = 0; down <= 5; down++) {
                    sketch.set(frame.at(right, -down, out), wall || down > 0 ? Blocks.COBBLESTONE : Blocks.OAK_PLANKS);
                }
                int gable = Math.abs(out) == 3 ? 6 - Math.abs(right) : 3;
                for (int up = 1; up <= 7; up++) {
                    boolean window = up == 2 && (Math.abs(right) == 3 && out == 0 || out == 3 && Math.abs(right) == 2);
                    sketch.set(frame.at(right, up, out), !wall || up > gable ? Blocks.AIR : corner ? Blocks.OAK_LOG : window ? Blocks.GLASS_PANE : up == 1 ? Blocks.COBBLESTONE : Works.mix(frame.at(right, up, out), 5) == 0 ? Blocks.BIRCH_PLANKS : Blocks.OAK_PLANKS);
                }
            }
        }
        for (int out = -4; out <= 4; out++) {
            sketch.set(frame.at(0, 7, out), Blocks.OAK_PLANKS);
            for (int flank : new int[] {-1, 1}) {
                for (int right = 1; right <= 4; right++) {
                    sketch.set(frame.at(flank * right, 7 - right, out), Sketch.stairs(Works.mix(frame.at(flank * right, 7, out), 6) == 0 ? Blocks.SPRUCE_STAIRS : Blocks.OAK_STAIRS, flank > 0 ? frame.left() : frame.right()));
                }
            }
        }
        sketch.door(frame.at(0, 1, 3), frame.front(), Blocks.OAK_DOOR);
        for (int flank : new int[] {-1, 1}) {
            sketch.bed(frame.at(flank * 2, 1, -1), frame.back(), flank < 0 ? Blocks.LIGHT_BLUE_BED : Blocks.YELLOW_BED);
            sketch.bed(frame.at(flank * 2, 1, 1), frame.back(), flank < 0 ? Blocks.ORANGE_BED : Blocks.LIME_BED);
        }
        sketch.set(frame.at(0, 1, -2), Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, frame.front()));
        sketch.set(frame.at(2, 1, 2), Blocks.CRAFTING_TABLE);
        sketch.set(frame.at(-2, 1, 2), Blocks.FLOWER_POT);
        sketch.set(frame.at(0, 6, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int up = -1; up <= 8; up++) {
            sketch.set(frame.at(1, up, -4), up == 8 ? Blocks.COBBLESTONE_WALL : Blocks.COBBLESTONE);
        }
        BlockPos fire = ownFire(village);
        sketch.set(fire, Blocks.CAMPFIRE);
        sketch.set(fire.relative(frame.right(), 2), beam(Blocks.OAK_LOG, frame.front().getAxis()));
        sketch.set(fire.relative(frame.right(), 2).relative(frame.front()), beam(Blocks.OAK_LOG, frame.front().getAxis()));
    }

    private static BlockState beam(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    static Sketch grown(Frame village, Size size) {
        Sketch sketch = new Sketch();
        switch (size) {
            case SMALL -> {}
            case WALL -> {
                wall(sketch, village);
                WITH_WALL.forEach(home -> Homes.build(sketch, village, home));
            }
            case MARKET -> {
                market(sketch, village);
                WITH_MARKET.forEach(home -> Homes.build(sketch, village, home));
                tower(sketch, village, TOWER_TOP, false);
            }
            case TOWER -> finish(sketch, village, TOWER_TOP, true);
        }
        return sketch;
    }

    private static Block stone(BlockPos at) {
        return switch (Works.mix(at, 8)) {
            case 0, 1 -> Blocks.COBBLESTONE;
            case 2 -> Blocks.ANDESITE;
            case 3 -> Blocks.CRACKED_STONE_BRICKS;
            default -> Blocks.STONE_BRICKS;
        };
    }

    private static boolean gate(int right, int out) {
        return Math.abs(right) <= GATE || right > 0 && Math.abs(out) <= GATE - 1;
    }

    private static void wall(Sketch sketch, Frame village) {
        int reach = (int) RING + 3;
        for (int right = -reach; right <= reach; right++) {
            for (int out = -reach; out <= reach; out++) {
                double off = Math.hypot(right, out) - RING;
                if (Math.abs(off) > THICK / 2 + 0.3) {
                    continue;
                }
                BlockPos foot = village.at(right, 0, out);
                boolean gate = gate(right, out);
                boolean outer = off > 0;
                int high = WALL_HIGH + (outer ? 1 + Math.floorMod(right + out, 2) : 0);
                for (int up = gate ? WALL_HIGH : -3; up <= high; up++) {
                    sketch.set(foot.above(up), gate && up == WALL_HIGH ? Blocks.SPRUCE_PLANKS : up == WALL_HIGH && !outer ? Blocks.STONE_BRICK_SLAB : stone(foot.above(up)));
                }
            }
        }
        for (int[] post : new int[][] {{-GATE - 2, 38, 0}, {GATE + 2, 38, 0}, {-GATE - 2, -38, 0}, {GATE + 2, -38, 0}, {38, -GATE - 1, 1}, {38, GATE + 1, 1}}) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    boolean within = post[2] == 0 ? Math.abs(post[0] + dx) <= GATE : Math.abs(post[1] + dz) < GATE;
                    for (int up = -3; up <= WALL_HIGH + 3 && !within; up++) {
                        BlockPos at = village.at(post[0] + dx, up, post[1] + dz);
                        boolean merlon = up == WALL_HIGH + 3;
                        if (!merlon || Math.abs(dx) + Math.abs(dz) == 2) {
                            sketch.set(at, stone(at));
                        }
                    }
                }
            }
            sketch.set(village.at(post[0], WALL_HIGH + 3, post[1]), Blocks.CAMPFIRE);
        }
    }

    private static void market(Sketch sketch, Frame village) {
        int[][] stalls = {{6, -6}, {-6, 1}, {6, 6}, {-2, -7}};
        Block[][] cloths = {{Blocks.RED_WOOL, Blocks.WHITE_WOOL}, {Blocks.GREEN_WOOL, Blocks.YELLOW_WOOL}, {Blocks.BLUE_WOOL, Blocks.WHITE_WOOL}, {Blocks.ORANGE_WOOL, Blocks.BROWN_WOOL}};
        Block[][] wares = {{Blocks.BARREL, Blocks.LANTERN, Blocks.DECORATED_POT}, {Blocks.MELON, Blocks.PUMPKIN, Blocks.HAY_BLOCK}, {Blocks.LIGHT_BLUE_WOOL, Blocks.LOOM, Blocks.PINK_WOOL}, {Blocks.CAKE, Blocks.BARREL, Blocks.HONEYCOMB_BLOCK}};
        for (int each = 0; each < stalls.length; each++) {
            int right = stalls[each][0];
            int out = stalls[each][1];
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int up = 1; up <= 3; up++) {
                        sketch.set(village.at(right + dx, up, out + dz), Blocks.AIR);
                    }
                    if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                        sketch.set(village.at(right + dx, 1, out + dz), Blocks.SPRUCE_FENCE);
                        sketch.set(village.at(right + dx, 2, out + dz), Blocks.SPRUCE_FENCE);
                    }
                    sketch.set(village.at(right + dx, 3, out + dz), cloths[each][Math.floorMod(dx, 2)]);
                }
                sketch.set(village.at(right + dx, 1, out + (out > 0 ? -1 : 1)), dx == 0 ? Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP) : Blocks.SPRUCE_FENCE.defaultBlockState());
            }
            for (int ware = 0; ware < wares[each].length; ware++) {
                sketch.set(village.at(right + 2 - (ware == 2 ? 4 : 0), ware == 1 ? 2 : 1, out), ware == 1 && wares[each][1] == Blocks.LANTERN ? Blocks.LANTERN : wares[each][ware]);
            }
        }
        for (int flank = -1; flank <= 1; flank += 2) {
            for (int up = 1; up <= 5; up++) {
                sketch.set(village.at(flank * 9, up, 9), Blocks.SPRUCE_FENCE);
                sketch.set(village.at(flank * 9, up, -9), Blocks.SPRUCE_FENCE);
            }
        }
        for (int right = -8; right <= 8; right++) {
            int sags = 5 - (Math.abs(right) < 5 ? 1 : 0);
            for (int out : new int[] {-9, 9}) {
                sketch.set(village.at(right, sags, out), Blocks.CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, village.right().getAxis()));
                if (Math.floorMod(right, 4) == 2) {
                    sketch.set(village.at(right, sags - 1, out), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
            }
        }
    }

    private static void tower(Sketch sketch, Frame village, int top, boolean whole) {
        Frame frame = tower(village);
        int half = TOWER_HALF;
        for (int right = -half - 1; right <= half + 1; right++) {
            for (int out = -half - 1; out <= half + 1; out++) {
                boolean beyond = Math.abs(right) > half || Math.abs(out) > half;
                boolean wall = !beyond && (Math.abs(right) == half || Math.abs(out) == half);
                boolean corner = Math.abs(right) >= half && Math.abs(out) >= half;
                for (int up = beyond ? top - 1 : -4; up <= top + 2; up++) {
                    BlockPos at = frame.at(right, up, out);
                    boolean window = wall && !corner && up % 6 == 4 && (right == 0 || out == 0);
                    boolean door = out == half && right == 0 && (up == 1 || up == 2);
                    if (up == top - 1 && beyond && !corner) {
                        Direction inwards = Math.abs(right) > half ? right > 0 ? frame.left() : frame.right() : out > 0 ? frame.back() : frame.front();
                        sketch.set(at, Sketch.stairs(Blocks.STONE_BRICK_STAIRS, inwards).setValue(StairBlock.HALF, Half.TOP));
                    } else if (up == top) {
                        sketch.set(at, beyond ? Blocks.STONE_BRICKS : Blocks.SPRUCE_PLANKS);
                    } else if (up > top) {
                        boolean rim = Math.max(Math.abs(right), Math.abs(out)) == half + 1;
                        sketch.set(at, rim && (up == top + 1 || Math.floorMod(right + out, 2) == 0 || corner) ? stone(at) : Blocks.AIR);
                    } else if (!beyond && !door) {
                        sketch.set(at, wall ? window ? Blocks.IRON_BARS : stone(at) : up == 0 ? Blocks.SPRUCE_PLANKS : up < 0 ? Blocks.COBBLESTONE : Blocks.AIR);
                    } else if (!beyond) {
                        sketch.set(at, Blocks.AIR);
                    }
                }
            }
        }
        sketch.door(frame.at(0, 1, half), frame.front(), Blocks.SPRUCE_DOOR);
        for (int up = 1; up <= top; up++) {
            sketch.set(frame.at(0, up, 1 - half), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, frame.front()));
            if (up % 6 == 0 && up < top) {
                for (int right = 1 - half; right < half; right++) {
                    for (int out = 1 - half; out < half; out++) {
                        if (right != 0 || out != 1 - half) {
                            sketch.set(frame.at(right, up, out), Blocks.SPRUCE_PLANKS);
                        }
                    }
                }
                sketch.set(frame.at(half - 1, up + 1, half - 1), Blocks.LANTERN);
            }
        }
        sketch.set(frame.at(0, 0, half + 1), Blocks.STONE_BRICKS);
        finish(sketch, village, top, whole);
    }

    private static void finish(Sketch sketch, Frame village, int top, boolean whole) {
        Frame frame = tower(village);
        int rim = TOWER_HALF + 1;
        for (int[] at : new int[][] {{-rim, rim}, {rim, rim}, {-rim, -rim}, {rim, -rim}, {-rim, 0}, {rim, 0}, {-2, -rim}, {2, -rim}}) {
            for (int up = top + 1; whole && up <= top + 6; up++) {
                sketch.set(frame.at(at[0], up, at[1]), up == top + 6 ? Blocks.BRICK_WALL : Blocks.BRICKS);
            }
        }
        BlockPos gap = gap(village);
        sketch.set(gap.relative(frame.right()), Blocks.STONE_BRICKS);
        sketch.set(gap.relative(frame.left()), Blocks.STONE_BRICKS);
        sketch.set(gap, whole ? Blocks.CHISELED_STONE_BRICKS : Blocks.AIR);
        if (whole) {
            for (int up = 1; up <= 5; up++) {
                sketch.set(frame.at(0, top + up, 0), Blocks.SPRUCE_FENCE);
            }
            for (int along = 1; along <= 3; along++) {
                sketch.set(frame.at(along, top + 5, 0), along % 2 == 0 ? Blocks.YELLOW_WOOL : Blocks.RED_WOOL);
                sketch.set(frame.at(along, top + 4, 0), along % 2 == 0 ? Blocks.RED_WOOL : Blocks.YELLOW_WOOL);
            }
        }
    }

    static Sketch lowered(Frame village) {
        Sketch sketch = new Sketch();
        Frame frame = tower(village);
        int half = TOWER_HALF + 1;
        for (int right = -half; right <= half; right++) {
            for (int out = -half; out <= half; out++) {
                boolean rim = Math.max(Math.abs(right), Math.abs(out)) == TOWER_HALF;
                for (int up = TOWER_TOP + 7; up >= 1; up--) {
                    BlockPos at = frame.at(right, up, out);
                    boolean door = right == 0 && out == TOWER_HALF && up < 3;
                    if (!door) {
                        sketch.set(at, up == 1 && rim ? Blocks.COBBLESTONE_WALL : Blocks.AIR);
                    } else {
                        sketch.set(at, Blocks.AIR);
                    }
                }
                sketch.set(frame.at(right, 0, out), rim ? Blocks.COBBLESTONE : Blocks.GRASS_BLOCK);
            }
        }
        oak(sketch, tower(village).at(0, 0, 0), 5);
        for (int[] flower : new int[][] {{-2, 1}, {1, -2}, {2, 2}, {-1, 2}, {-2, -1}}) {
            sketch.set(frame.at(flower[0], 1, flower[1]), Blocks.PINK_TULIP);
        }
        return sketch;
    }

    static Sketch burnt(ServerLevel level, Frame village, Size size) {
        Sketch sketch = new Sketch();
        for (int right = -FLAT; right <= FLAT; right++) {
            for (int out = -FLAT; out <= FLAT; out++) {
                BlockPos ground = village.at(right, 0, out);
                if (Math.hypot(right, out) < RING - 2 && Homes.singed(ground)) {
                    sketch.set(ground, Homes.charred(ground));
                    sketch.set(ground.above(), Blocks.AIR);
                }
            }
        }
        for (int[] tree : new int[][] {{-22, 9, 6}, {21, -14, 5}, {-5, 31, 5}, {20, 30, 6}, {-19, 30, 5}, {-20, -31, 6}}) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int up = tree[2] - 2; up <= tree[2] + 1; up++) {
                        sketch.set(village.at(tree[0] + dx, up, tree[1] + dz), Blocks.AIR);
                    }
                }
            }
            for (int up = 1; up < tree[2]; up++) {
                sketch.set(village.at(tree[0], up, tree[1]), up < tree[2] - 1 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_FENCE);
            }
        }
        for (int right = -10; right <= 10; right++) {
            for (int out = -10; out <= 10; out++) {
                boolean well = Math.max(Math.abs(right), Math.abs(out)) <= 2;
                for (int up = well ? 2 : 1; up <= 7; up++) {
                    sketch.set(village.at(right, up, out), Blocks.AIR);
                }
            }
        }
        homes(size).forEach(home -> Homes.burn(sketch, village, home));
        if (size.ordinal() >= Size.MARKET.ordinal()) {
            Frame frame = tower(village);
            for (int right = -2; right <= 2; right++) {
                for (int out = -2; out <= 2; out++) {
                    for (int up = 1; up <= TOWER_TOP + 1; up++) {
                        sketch.set(frame.at(right, up, out), Blocks.AIR);
                    }
                }
            }
            for (int along = 0; along <= 3; along++) {
                for (int up = TOWER_TOP + 1; up <= TOWER_TOP + 5; up++) {
                    sketch.set(frame.at(along, up, 0), Blocks.AIR);
                }
            }
            sketch.set(frame.at(0, 1, TOWER_HALF), Blocks.AIR);
            sketch.set(frame.at(0, 2, TOWER_HALF), Blocks.AIR);
        }
        for (int[] smoulder : SQUARE_FIRES) {
            sketch.set(village.at(smoulder[0], 1, smoulder[1]), Blocks.CAMPFIRE);
        }
        tents(level, sketch, village);
        return sketch;
    }

    static List<BlockPos> fires(Frame village, Size size) {
        List<BlockPos> fires = new ArrayList<>();
        for (Home home : homes(size)) {
            Frame frame = home.frame(village);
            fires.add(frame.at(home.wide(), 2, home.deep()));
            fires.add(frame.at(-1, home.ridge() - 1, home.deep() - 1));
            fires.add(frame.at(1, home.ridge() - 1, 1 - home.deep()));
            fires.add(frame.at(-home.wide(), home.ridge() / 2, 0));
        }
        List.of(SQUARE_FIRES).forEach(at -> fires.add(village.at(at[0], 1, at[1])));
        fires.add(tower(village).at(0, TOWER_TOP + 1, 0));
        return fires;
    }

    static List<BlockPos> glow(Frame village, Size size) {
        List<BlockPos> glow = new ArrayList<>(homes(size).stream().map(home -> home.frame(village).at(0, home.ridge() + 4, 0)).toList());
        for (int out = -OWN_OUT; out <= OWN_OUT + 6; out += 10) {
            glow.add(village.at(0, 13, out));
        }
        for (int degrees = 0; degrees < 360; degrees += 20) {
            glow.add(village.at((int) (Math.cos(Math.toRadians(degrees)) * (RING + 6)), 7, (int) (Math.sin(Math.toRadians(degrees)) * (RING + 6))));
        }
        return glow;
    }

    private static void tents(ServerLevel level, Sketch sketch, Frame village) {
        int[][] tents = {{-9, 50}, {-9, 56}, {-3, 58}};
        Block[] cloths = {Blocks.WHITE_WOOL, Blocks.BROWN_WOOL, Blocks.LIGHT_GRAY_WOOL};
        for (int each = 0; each < tents.length; each++) {
            BlockPos middle = village.at(tents[each][0], 0, tents[each][1]);
            int height = Land.ground(level, middle.getX(), middle.getZ()).getY();
            for (int out = -2; out <= 2; out++) {
                for (int right = -2; right <= 2; right++) {
                    BlockPos at = village.at(tents[each][0] + right, 0, tents[each][1] + out).atY(height);
                    sketch.set(at, Blocks.COARSE_DIRT);
                    int up = 3 - Math.abs(right);
                    for (int clear = 1; clear <= 3; clear++) {
                        sketch.set(at.above(clear), clear == up ? cloths[each] : Blocks.AIR);
                    }
                    if (Math.abs(right) <= 1 && out % 2 == 0) {
                        sketch.set(at.above(), Blocks.HAY_BLOCK);
                    }
                }
            }
        }
    }

    static Sketch road(ServerLevel level, Frame village) {
        Sketch sketch = new Sketch();
        for (int out = CART_OUT - 6; out < -FLAT; out++) {
            for (int right = -2; right <= 6; right++) {
                boolean bog = out < CART_OUT + 5 && out > CART_OUT - 5;
                double bends = Math.sin(out * 0.17) * 1.1;
                if (Math.abs(right + bends) >= 2.1 && !(bog && right > -2)) {
                    continue;
                }
                BlockPos ground = Land.ground(level, village.at(right, 0, out).getX(), village.at(right, 0, out).getZ());
                if (level.getFluidState(ground).isEmpty() && Works.mix(ground, 6) != 0) {
                    sketch.set(ground, bog ? Blocks.MUD : path(ground));
                    sketch.set(ground.above(), Blocks.AIR);
                }
            }
        }
        return sketch;
    }

    static Sketch cart(Frame cart) {
        Sketch sketch = new Sketch();
        for (int right = -1; right <= 1; right++) {
            for (int out = -2; out <= 2; out++) {
                sketch.set(cart.at(right, 1, out), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP));
                boolean rim = Math.abs(right) == 1;
                sketch.set(cart.at(right, 2, out), rim ? Blocks.SPRUCE_FENCE : out == 2 ? Blocks.AIR : out % 2 == 0 ? Blocks.BARREL : Blocks.HAY_BLOCK);
                if (out > -2 && out < 2) {
                    sketch.set(cart.at(right, 4 - Math.abs(right) / 2, out), Blocks.WHITE_WOOL);
                    sketch.set(cart.at(right, 3, out), rim ? Blocks.SPRUCE_FENCE : Blocks.AIR);
                    sketch.set(cart.at(right, 4, out), Blocks.WHITE_WOOL);
                }
            }
        }
        for (int flank : new int[] {-2, 2}) {
            for (int out : new int[] {-1, 2}) {
                sketch.set(cart.at(flank, 1, out), Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN, true).setValue(BlockStateProperties.HORIZONTAL_FACING, flank < 0 ? cart.left() : cart.right()));
            }
        }
        for (int out = 3; out <= 4; out++) {
            sketch.set(cart.at(0, 1, out), Blocks.SPRUCE_FENCE);
        }
        return sketch;
    }

    static Sketch uncarted(Frame cart) {
        Sketch sketch = new Sketch();
        for (int right = -2; right <= 2; right++) {
            for (int out = -2; out <= 4; out++) {
                for (int up = 1; up <= 4; up++) {
                    sketch.set(cart.at(right, up, out), Blocks.AIR);
                }
            }
        }
        return sketch;
    }

    private static int smooth(ServerLevel level, BlockPos at) {
        int sum = 0;
        int count = 0;
        for (int dx = -6; dx <= 6; dx += 3) {
            for (int dz = -6; dz <= 6; dz += 3) {
                sum += Land.ground(level, at.getX() + dx, at.getZ() + dz).getY();
                count++;
            }
        }
        return Math.round((float) sum / count);
    }

    static Sketch field(ServerLevel level, Frame village) {
        Sketch sketch = new Sketch();
        BlockPos middle = field(village);
        int reach = FIELD + FIELD_FADES;
        for (int right = -reach; right <= reach; right++) {
            for (int out = -reach; out <= reach; out++) {
                double beyond = Math.max(Math.abs(right), Math.abs(out)) - FIELD;
                BlockPos column = village.at(FIELD_OUT + right, 0, out);
                BlockPos was = Land.ground(level, column.getX(), column.getZ());
                double share = share(beyond, 0, FIELD_FADES);
                if (share >= 1) {
                    continue;
                }
                int height = (int) Math.round(Mth.lerp(share, smooth(level, column), was.getY()));
                boolean lane = right < 1 - FIELD && Math.abs(out) < 2;
                level(level, sketch, column, height, lane ? path(column).defaultBlockState() : turf(level, was));
                if (beyond > 0 || lane) {
                    continue;
                }
                BlockPos at = column.atY(height);
                if (beyond == 0) {
                    sketch.set(at.above(), Works.mix(at, 4) == 0 ? Blocks.AIR : Blocks.SPRUCE_FENCE);
                    continue;
                }
                crop(sketch, at, right, out, true);
            }
        }
        for (int[] rock : ROCKS) {
            rock(level, sketch, village.at(FIELD_OUT + rock[0], 0, rock[1]), rock[2]);
        }
        for (int[] tree : TREES) {
            BlockPos at = village.at(FIELD_OUT + tree[0], 0, tree[1]);
            BlockPos foot = at.atY(smooth(level, at));
            oak(sketch, foot, tree[2]);
        }
        return sketch;
    }

    static final int[][] ROCKS = {{-9, 10, 2}, {11, -11, 2}, {13, 9, 1}};
    static final int[][] TREES = {{-11, -9, 6}, {3, 14, 5}, {-2, -14, 6}};

    private static void rock(ServerLevel level, Sketch sketch, BlockPos at, int wide) {
        BlockPos base = at.atY(smooth(level, at));
        for (int dx = -wide; dx <= wide; dx++) {
            for (int dz = -wide; dz <= wide; dz++) {
                for (int up = -1; up <= wide + 1; up++) {
                    if (Math.hypot(Math.hypot(dx, dz), up * 0.8) < wide + 0.4) {
                        BlockPos here = base.offset(dx, up, dz);
                        sketch.set(here, Works.mix(here, 4) == 0 ? Blocks.MOSSY_COBBLESTONE : Works.mix(here, 4) == 1 ? Blocks.ANDESITE : Blocks.STONE);
                    }
                }
            }
        }
    }

    private static void crop(Sketch sketch, BlockPos at, int right, int out, boolean dug) {
        boolean ditch = Math.floorMod(right, 9) == 4;
        boolean torn = dug && Math.sin(right * 0.5) * Math.cos(out * 0.4) + Math.sin((right + out) * 0.3) > -0.25;
        if (torn) {
            sketch.set(at, Works.mix(at, 3) == 0 ? Blocks.ROOTED_DIRT : Works.mix(at, 3) == 1 ? Blocks.COARSE_DIRT : Blocks.MUD);
            sketch.set(at.above(), Works.mix(at, 13) == 0 ? Blocks.DEAD_BUSH : Blocks.AIR);
            return;
        }
        sketch.set(at, ditch ? Blocks.PACKED_MUD.defaultBlockState() : Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
        sketch.set(at.above(), ditch ? Blocks.AIR.defaultBlockState() : Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 5 + Works.mix(at, 3)));
    }

    static Sketch planted(ServerLevel level, Frame village) {
        Sketch sketch = new Sketch();
        for (int right = 1 - FIELD; right < FIELD; right++) {
            for (int out = 1 - FIELD; out < FIELD; out++) {
                BlockPos column = village.at(FIELD_OUT + right, 0, out);
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                BlockState now = level.getBlockState(ground);
                if ((now.is(BlockTags.DIRT) || now.is(Blocks.FARMLAND) || now.is(Blocks.MUD)) && level.getBlockState(ground.above()).canBeReplaced() && !(right < 1 - FIELD && Math.abs(out) < 2)) {
                    crop(sketch, ground, right, out, false);
                }
            }
        }
        return sketch;
    }
}
