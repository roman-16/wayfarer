package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class Keep {
    static final int FLOORS = 3;
    static final int HALF = 10;
    static final int STOREY = 8;
    static final int TOWER = 11;
    private static final int BASE = Hill.PLAZA;
    private static final int BOXES = 4;
    private static final int CORRIDOR_BACK = -5;
    private static final int CORRIDOR_FRONT = -1;
    private static final int FOOTING = 3;
    private static final int LOFT = BASE + STOREY * FLOORS;
    private static final int OPEN_TOP = 6;
    private static final int PARTING = 2;
    private static final int TURN = 8;
    private static final int TOWER_TOP = BASE + STOREY * 6;
    private static final int[][] ROUND = {{-1, 1}, {0, 1}, {1, 1}, {1, 0}, {1, -1}, {0, -1}, {-1, -1}, {-1, 0}};

    private Keep() {}

    static int floor(int floor) {
        return BASE + STOREY * floor;
    }

    static BlockPos seat(Frame town) {
        return town.at(0, BASE + 1, 0);
    }

    static BlockPos show(Frame town) {
        return town.at(TOWER, TOWER_TOP + 1 + BOXES, 2 - TOWER);
    }

    static BlockPos tinCrown(Frame town) {
        return town.at(TOWER - 2, TOWER_TOP + 1, -TOWER);
    }

    static List<BlockPos> gate(Frame town) {
        List<BlockPos> gate = new ArrayList<>();
        for (int right = -1; right <= 1; right++) {
            for (int up = 1; up <= 4; up++) {
                gate.add(town.at(right, BASE + up, HALF));
            }
        }
        return gate;
    }

    static BlockPos sideDoor(Frame town) {
        return town.at(-HALF, BASE + 1, -7);
    }

    static BlockPos guestBed(Frame town, int each) {
        return town.at(new int[] {4, 6, 8, 8}[each % 4], floor(1) + 1, each % 4 == 3 ? 5 : 8);
    }

    static boolean inside(Frame town, BlockPos at) {
        BlockPos off = at.subtract(town.origin());
        int right = off.getX() * town.right().getStepX() + off.getZ() * town.right().getStepZ();
        int out = off.getX() * town.front().getStepX() + off.getZ() * town.front().getStepZ();
        return Math.abs(right) < HALF + 4 && Math.abs(out) < HALF + 4 && off.getY() > BASE && off.getY() <= TOWER_TOP;
    }

    static void build(Sketch sketch, Frame town) {
        shell(sketch, town);
        roof(sketch, town);
        for (int floor = 0; floor < FLOORS; floor++) {
            walls(sketch, town, floor);
        }
        hall(sketch, town);
        kitchen(sketch, town);
        library(sketch, town);
        guests(sketch, town);
        music(sketch, town);
        chamber(sketch, town);
        maps(sketch, town);
        armoury(sketch, town);
        towers(sketch, town);
        stairs(sketch, town);
        court(sketch, town);
    }

    private static void shell(Sketch sketch, Frame town) {
        for (int right = -HALF; right <= HALF; right++) {
            for (int out = -HALF; out <= HALF; out++) {
                int far = Math.max(Math.abs(right), Math.abs(out));
                int near = Math.min(Math.abs(right), Math.abs(out));
                boolean shell = far == HALF;
                for (int up = BASE - FOOTING; up <= LOFT; up++) {
                    BlockPos at = town.at(right, up, out);
                    int floor = Math.floorMod(up - BASE, STOREY);
                    boolean window = shell && up > BASE && floor >= 3 && floor <= 5 && Math.floorMod(near, 4) == 2 && near < HALF - 1;
                    boolean rib = shell && near % 4 == 0;
                    sketch.set(at, window ? Blocks.CYAN_STAINED_GLASS_PANE : shell ? rib || up <= BASE + 1 ? Blocks.POLISHED_ANDESITE : Hill.pale(at) : up < BASE ? Hill.stone(at) : floor == 0 ? tiles(right, out, up) : Blocks.AIR);
                }
                if (shell && near % 4 == 0 && !(out == HALF && right == 0)) {
                    Direction outward = Math.abs(right) == HALF ? right > 0 ? town.right() : town.left() : out > 0 ? town.front() : town.back();
                    for (int up = BASE - 1; up <= LOFT; up++) {
                        sketch.set(town.at(right, up, out).relative(outward), up == LOFT ? Houses.under(Blocks.STONE_BRICK_STAIRS, outward.getOpposite()) : Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
            }
        }
        gate(town).forEach(at -> sketch.set(at, Blocks.IRON_BARS));
        for (int right = -2; right <= 2; right++) {
            sketch.set(town.at(right, BASE + 5, HALF), Blocks.CHISELED_STONE_BRICKS);
        }
        for (int flank : new int[] {-2, 2}) {
            for (int up = 1; up <= 5; up++) {
                sketch.set(town.at(flank, BASE + up, HALF), Blocks.CHISELED_STONE_BRICKS);
            }
            sketch.set(town.at(flank * 2, BASE + 3, HALF + 2), Houses.lantern());
            sketch.set(town.at(flank * 2, BASE + 4, HALF + 2), Blocks.STONE_BRICK_WALL);
            for (int up : new int[] {11, 15, 19}) {
                sketch.set(town.at(flank * 3, BASE + up, HALF + 1), Blocks.CYAN_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, town.front()));
            }
        }
    }

    private static Block tiles(int right, int out, int up) {
        return up > BASE ? Blocks.DARK_OAK_PLANKS : Math.floorMod(right + out, 2) == 0 ? Blocks.POLISHED_DIORITE : Blocks.POLISHED_ANDESITE;
    }

    private static void roof(Sketch sketch, Frame town) {
        int half = HALF + 1;
        for (int along = -half; along <= half; along++) {
            for (int aside = -half; aside <= half; aside++) {
                int up = LOFT + 1 + half - Math.abs(aside);
                BlockPos at = town.at(aside, up, along);
                if (aside == 0) {
                    sketch.set(at, Blocks.WAXED_OXIDIZED_CUT_COPPER);
                    sketch.set(at.above(), Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB);
                } else {
                    sketch.set(at, Sketch.stairs(Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS, aside > 0 ? town.left() : town.right()));
                }
                for (int y = LOFT + 1; y < up; y++) {
                    BlockPos in = town.at(aside, y, along);
                    boolean rose = Math.abs(aside) < 3 && y > LOFT + 3 && y < LOFT + 8;
                    sketch.set(in, Math.abs(along) != HALF ? Blocks.AIR : rose ? Blocks.CYAN_STAINED_GLASS_PANE : Hill.pale(in));
                }
            }
        }
    }

    private static void walls(Sketch sketch, Frame town, int floor) {
        for (int up = 1; up < STOREY; up++) {
            for (int right = 1 - HALF; right < HALF; right++) {
                if (floor > 0) {
                    boolean door = (right == -4 || right == 6) && up < 4;
                    wall(sketch, town, right, floor(floor) + up, CORRIDOR_FRONT, door);
                }
                boolean door = (right == CORRIDOR_BACK || right >= 5 && right <= 7) && up < 4;
                wall(sketch, town, right, floor(floor) + up, CORRIDOR_BACK, door);
            }
            for (int out = 1 - HALF; out < HALF; out++) {
                if (out < CORRIDOR_BACK || floor > 0 && out > CORRIDOR_FRONT) {
                    wall(sketch, town, PARTING, floor(floor) + up, out, false);
                }
            }
        }
        for (int right = 2 - HALF; floor > 0 && right < HALF; right += 4) {
            sketch.set(town.at(right, floor(floor) + STOREY - 1, -3), Houses.lantern());
        }
        if (floor > 0) {
            for (int right = 1 - HALF; right < HALF; right++) {
                sketch.set(town.at(right, floor(floor) + 1, -3), Blocks.RED_CARPET);
            }
        }
        sketch.set(town.at(6, floor(floor) + STOREY - 1, -7), Houses.lantern());
    }

    private static void wall(Sketch sketch, Frame town, int right, int up, int out, boolean door) {
        BlockPos at = town.at(right, up, out);
        int floor = Math.floorMod(up - BASE, STOREY);
        sketch.set(at, door ? Blocks.AIR : floor == 1 ? Blocks.POLISHED_ANDESITE : floor == STOREY - 1 ? Blocks.DARK_OAK_PLANKS : Blocks.CALCITE);
    }

    private static BlockState candles(int many) {
        return Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, many).setValue(CandleBlock.LIT, true);
    }

    private static void chandelier(Sketch sketch, BlockPos ceiling) {
        sketch.set(ceiling, Blocks.CHAIN);
        sketch.set(ceiling.below(), Blocks.CHAIN);
        sketch.set(ceiling.below(2), Blocks.DARK_OAK_FENCE);
        for (Direction way : Direction.Plane.HORIZONTAL) {
            sketch.set(ceiling.below(2).relative(way), Blocks.DARK_OAK_FENCE);
            sketch.set(ceiling.below().relative(way), candles(3));
        }
    }

    static BlockPos table(Frame town) {
        return town.at(0, BASE + 1, 4);
    }

    static BlockPos headOfTable(Frame town) {
        return town.at(0, BASE + 1, 0);
    }

    static List<BlockPos> chairs(Frame town) {
        List<BlockPos> chairs = new ArrayList<>();
        for (int out : new int[] {2, 4, 6}) {
            chairs.add(town.at(-2, BASE + 1, out));
            chairs.add(town.at(2, BASE + 1, out));
        }
        return chairs;
    }

    private static void hall(Sketch sketch, Frame town) {
        for (int out = 1; out <= 7; out++) {
            BlockPos at = town.at(0, BASE + 1, out);
            sketch.set(at, Houses.top(Blocks.DARK_OAK_SLAB));
            sketch.set(at.above(), out % 3 == 1 ? candles(2) : out == 2 ? Blocks.CAKE.defaultBlockState() : out % 2 == 0 ? Blocks.CYAN_CARPET.defaultBlockState() : Blocks.WHITE_CARPET.defaultBlockState());
        }
        for (BlockPos chair : chairs(town)) {
            sketch.set(chair, Sketch.stairs(Blocks.DARK_OAK_STAIRS, side(town, chair)));
        }
        sketch.set(headOfTable(town), Sketch.stairs(Blocks.DARK_OAK_STAIRS, town.back()));
        for (int right = -3; right <= 3; right++) {
            sketch.set(town.at(right, BASE + 5, -3), right % 2 == 0 ? Blocks.CYAN_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, town.front()) : Blocks.AIR.defaultBlockState());
        }
        for (int out = 3; out <= 7; out++) {
            boolean fire = out > 3 && out < 7;
            for (int up = 1; up <= 5; up++) {
                sketch.set(town.at(1 - HALF, BASE + up, out), fire && up < 3 ? Blocks.AIR : up == 3 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
            }
            if (fire) {
                sketch.set(town.at(1 - HALF, BASE, out), Blocks.NETHERRACK);
                sketch.set(town.at(1 - HALF, BASE + 1, out), Blocks.CAMPFIRE);
            }
        }
        chandelier(sketch, town.at(0, BASE + STOREY - 1, 2));
        chandelier(sketch, town.at(0, BASE + STOREY - 1, 6));
        for (int out : new int[] {1, 7}) {
            sketch.set(town.at(HALF - 1, BASE + 1, out), Houses.turned(Blocks.CHISELED_BOOKSHELF, town.left()));
            sketch.set(town.at(HALF - 1, BASE + 2, out), candles(4));
        }
        sketch.set(town.at(HALF - 1, BASE + 1, 4), Blocks.DECORATED_POT);
    }

    private static Direction side(Frame town, BlockPos chair) {
        BlockPos off = chair.subtract(town.origin());
        return off.getX() * town.right().getStepX() + off.getZ() * town.right().getStepZ() > 0 ? town.right() : town.left();
    }

    static BlockPos bench(Frame town) {
        return town.at(-3, BASE + 1, -7);
    }

    private static void kitchen(Sketch sketch, Frame town) {
        for (int right = 3 - HALF; right <= PARTING - 2; right++) {
            sketch.set(town.at(right, BASE + 1, 1 - HALF), switch (Math.floorMod(right, 4)) {
                case 0 -> Houses.turned(Blocks.SMOKER, town.front());
                case 1 -> Houses.turned(Blocks.FURNACE, town.front());
                case 2 -> Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3);
                default -> Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
            });
            sketch.set(town.at(right, BASE + 4, 1 - HALF), right % 2 == 0 ? Houses.top(Blocks.DARK_OAK_SLAB) : Blocks.AIR.defaultBlockState());
        }
        sketch.set(bench(town), Sketch.stairs(Blocks.SPRUCE_STAIRS, town.left()));
        sketch.set(bench(town).relative(town.right()), Houses.top(Blocks.SPRUCE_SLAB));
        sketch.set(bench(town).relative(town.right()).above(), Blocks.CAKE);
        sketch.set(bench(town).relative(town.right(), 2), Houses.top(Blocks.SPRUCE_SLAB));
        sketch.set(town.at(-4, BASE + STOREY - 1, -7), Houses.lantern());
        sketch.door(sideDoor(town), town.left(), Blocks.IRON_DOOR);
        sketch.set(sideDoor(town).below(), Blocks.STONE_BRICKS);
    }

    static BlockPos armchair(Frame town) {
        return town.at(-6, floor(1) + 1, 6);
    }

    private static void library(Sketch sketch, Frame town) {
        int floor = floor(1);
        for (int right = 1 - HALF; right <= PARTING - 1; right++) {
            for (int up = 1; up <= 5; up++) {
                boolean window = Math.floorMod(Math.abs(right), 4) == 2 && up >= 3;
                if (!window) {
                    sketch.set(town.at(right, floor + up, HALF - 1), up == 3 && right % 3 == 0 ? Houses.turned(Blocks.CHISELED_BOOKSHELF, town.back()) : Blocks.BOOKSHELF.defaultBlockState());
                }
            }
        }
        for (int out : new int[] {1, 2}) {
            for (int up = 1; up <= 3; up++) {
                sketch.set(town.at(-1, floor + up, out + 2), Blocks.BOOKSHELF);
            }
        }
        sketch.set(armchair(town), Sketch.stairs(Blocks.DARK_OAK_STAIRS, town.left()));
        sketch.set(armchair(town).relative(town.right(), 2), Blocks.DARK_OAK_FENCE);
        sketch.set(armchair(town).relative(town.right(), 2).above(), Blocks.BROWN_CARPET);
        sketch.set(town.at(-7, floor + 1, 2), Houses.turned(Blocks.LECTERN, town.front()));
        for (int right = -8; right <= -4; right++) {
            for (int out = 3; out <= 5; out++) {
                sketch.set(town.at(right, floor + 1, out), (right + out) % 2 == 0 ? Blocks.CYAN_CARPET : Blocks.BLUE_CARPET);
            }
        }
        chandelier(sketch, town.at(-4, floor + STOREY - 1, 4));
    }

    private static void guests(Sketch sketch, Frame town) {
        int floor = floor(1);
        Block[] beds = {Blocks.CYAN_BED, Blocks.WHITE_BED, Blocks.CYAN_BED, Blocks.WHITE_BED};
        for (int each = 0; each < beds.length; each++) {
            BlockPos head = guestBed(town, each);
            sketch.bed(head.relative(town.back()), town.front(), beds[each]);
        }
        for (int right : new int[] {5, 7}) {
            sketch.set(town.at(right, floor + 1, 8), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            sketch.set(town.at(right, floor + 2, 8), candles(1));
        }
        sketch.set(town.at(3, floor + 1, 3), Houses.turned(Blocks.CHEST, town.right()).setValue(ChestBlock.FACING, town.right()));
        sketch.set(town.at(6, floor + 1, 3), Blocks.WHITE_CARPET);
        sketch.set(town.at(5, floor + 1, 3), Blocks.CYAN_CARPET);
        chandelier(sketch, town.at(6, floor + STOREY - 1, 4));
    }

    private static void music(Sketch sketch, Frame town) {
        int floor = floor(1);
        for (int right = -8; right <= 0; right += 2) {
            sketch.set(town.at(right, floor + 1, 1 - HALF), Blocks.NOTE_BLOCK);
        }
        sketch.set(town.at(-2, floor + 1, -7), Sketch.stairs(Blocks.DARK_OAK_STAIRS, town.right()));
        sketch.set(town.at(-8, floor + 1, -7), Blocks.JUKEBOX);
        sketch.set(town.at(-4, floor + STOREY - 1, -7), Houses.lantern());
    }

    static BlockPos fireside(Frame town) {
        return town.at(-6, floor(2) + 1, 6);
    }

    private static void chamber(Sketch sketch, Frame town) {
        int floor = floor(2);
        sketch.bed(town.at(0, floor + 1, 7), town.front(), Blocks.CYAN_BED);
        sketch.bed(town.at(-1, floor + 1, 7), town.front(), Blocks.CYAN_BED);
        for (int right : new int[] {-2, 1}) {
            for (int up = 1; up <= 4; up++) {
                sketch.set(town.at(right, floor + up, 6), Blocks.DARK_OAK_FENCE);
            }
        }
        for (int right = -2; right <= 1; right++) {
            for (int out = 6; out <= 9; out++) {
                sketch.set(town.at(right, floor + 5, out), Blocks.CYAN_WOOL);
            }
        }
        for (int out = 5; out <= 7; out++) {
            for (int up = 1; up <= 4; up++) {
                sketch.set(town.at(1 - HALF, floor + up, out), out == 6 && up < 3 ? Blocks.AIR : Blocks.STONE_BRICKS);
            }
        }
        sketch.set(town.at(1 - HALF, floor + 1, 6), Blocks.CAMPFIRE);
        sketch.set(town.at(1 - HALF, floor, 6), Blocks.STONE_BRICKS);
        sketch.set(fireside(town), Sketch.stairs(Blocks.DARK_OAK_STAIRS, town.right()));
        sketch.set(town.at(-7, floor + 1, 1), Houses.turned(Blocks.CHISELED_BOOKSHELF, town.front()));
        sketch.set(town.at(-8, floor + 1, 1), Blocks.DECORATED_POT);
        for (int right = -6; right <= -3; right++) {
            for (int out = 3; out <= 5; out++) {
                sketch.set(town.at(right, floor + 1, out), Blocks.WHITE_CARPET);
            }
        }
        chandelier(sketch, town.at(-4, floor + STOREY - 1, 3));
    }

    private static void maps(Sketch sketch, Frame town) {
        int floor = floor(2);
        Block[] island = {Blocks.BLUE_CONCRETE, Blocks.SAND, Blocks.GREEN_CONCRETE, Blocks.LIME_CONCRETE, Blocks.SNOW_BLOCK};
        for (int right = 3; right <= 9; right++) {
            for (int out = 1; out <= 8; out++) {
                double away = Math.hypot(right - 6, (out - 4.5) * 0.85) + Math.sin(right * 1.7 + out) * 0.4;
                sketch.set(town.at(right, floor, out), away > 3.3 ? island[0] : away > 2.6 ? island[1] : out > 6 ? island[1] : out < 2 ? island[4] : Math.floorMod(right * 3 + out, 4) == 0 ? island[3] : island[2]);
            }
        }
        sketch.set(town.at(6, floor + 1, 4), Blocks.LIGHTNING_ROD);
        sketch.set(town.at(3, floor + 1, 8), Houses.turned(Blocks.CARTOGRAPHY_TABLE, town.back()));
        sketch.set(town.at(9, floor + 1, 8), Houses.turned(Blocks.LECTERN, town.back()));
        sketch.set(town.at(6, floor + STOREY - 1, 4), Houses.lantern());
    }

    static BlockPos helmets(Frame town) {
        return town.at(-8, floor(2) + 1, 1 - HALF);
    }

    private static void armoury(Sketch sketch, Frame town) {
        int floor = floor(2);
        sketch.set(helmets(town), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, town.front()));
        sketch.set(town.at(-6, floor + 1, 1 - HALF), Houses.turned(Blocks.SMITHING_TABLE, town.front()));
        sketch.set(town.at(-4, floor + 1, 1 - HALF), Houses.turned(Blocks.GRINDSTONE, town.front()));
        sketch.set(town.at(-2, floor + 1, 1 - HALF), Houses.turned(Blocks.ANVIL, town.front()));
        sketch.set(town.at(-4, floor + STOREY - 1, -7), Houses.lantern());
    }

    private static void towers(Sketch sketch, Frame town) {
        Block copper = Blocks.WAXED_OXIDIZED_CUT_COPPER;
        Hill.tower(sketch, town, -TOWER, TOWER, BASE - FOOTING, 3, BASE + 30, 10, copper, true);
        Hill.tower(sketch, town, TOWER, TOWER, BASE - FOOTING, 3, BASE + 30, 10, copper, true);
        Hill.tower(sketch, town, -TOWER, -TOWER, BASE - FOOTING, 3, BASE + 24, 9, copper, true);
        Hill.tower(sketch, town, TOWER, -TOWER, BASE - FOOTING, 3, TOWER_TOP, 0, copper, true);
    }

    static double stair(int step) {
        return BASE + 1 + step * 0.5;
    }

    static int steps(int floor) {
        return floor * STOREY * 2;
    }

    static BlockPos step(Frame town, int step) {
        int[] off = ROUND[Math.floorMod(step, TURN)];
        return town.at(TOWER + off[0], (int) Math.floor(stair(step)), off[1] - TOWER);
    }

    private static void stairs(Sketch sketch, Frame town) {
        for (int up = BASE; up < TOWER_TOP; up++) {
            sketch.set(town.at(TOWER, up, -TOWER), Blocks.CHISELED_STONE_BRICKS);
            for (int[] niche : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                sketch.set(town.at(TOWER + niche[0], up, niche[1] - TOWER), Math.floorMod(up, 6) == 3 ? Blocks.LANTERN : Hill.stone(town.at(niche[0], up, niche[1])));
            }
        }
        int last = (TOWER_TOP - BASE) * 2;
        for (int step = last - OPEN_TOP; step < last; step++) {
            sketch.set(step(town, step).atY(town.origin().getY() + TOWER_TOP), Blocks.AIR);
        }
        for (int step = 0; step <= last; step++) {
            int[] off = ROUND[step % TURN];
            BlockPos at = town.at(TOWER + off[0], BASE + step / 2, off[1] - TOWER);
            sketch.set(step % 2 == 0 ? at : at.above(), step == last ? Blocks.SPRUCE_PLANKS.defaultBlockState() : step % 2 == 0 ? Houses.top(Blocks.STONE_BRICK_SLAB) : Blocks.STONE_BRICK_SLAB.defaultBlockState());
        }
        for (int floor = 0; floor < FLOORS; floor++) {
            for (int up = 1; up <= 3; up++) {
                sketch.set(town.at(HALF, floor(floor) + up, 1 - HALF), Blocks.AIR);
                sketch.set(town.at(HALF - 1, floor(floor) + up, -HALF), Blocks.AIR);
                sketch.set(town.at(HALF - 1, floor(floor) + up, 1 - HALF), Blocks.AIR);
            }
            sketch.set(town.at(HALF, floor(floor), 1 - HALF), Blocks.POLISHED_ANDESITE);
            sketch.set(town.at(HALF - 1, floor(floor), -HALF), Blocks.POLISHED_ANDESITE);
        }
        for (int box = 1; box <= BOXES; box++) {
            sketch.set(show(town).below(box), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        }
        sketch.set(tinCrown(town), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        sketch.set(tinCrown(town).above(), Things.TIN_CROWN.get());
    }

    private static void court(Sketch sketch, Frame town) {
        for (int flank : new int[] {-1, 1}) {
            for (int up = 1; up <= 5; up++) {
                sketch.set(town.at(flank * 5, BASE + up, 21), up == 5 ? Blocks.LANTERN : up == 1 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICK_WALL);
            }
            for (int out = 13; out <= 15; out++) {
                BlockPos bed = town.at(flank * 14, BASE, out);
                sketch.set(bed, Blocks.GRASS_BLOCK);
                sketch.set(bed.above(), out == 14 ? Blocks.ROSE_BUSH.defaultBlockState() : Blocks.BLUE_ORCHID.defaultBlockState());
                if (out == 14) {
                    sketch.set(bed.above(2), Blocks.ROSE_BUSH.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                }
            }
        }
    }
}
