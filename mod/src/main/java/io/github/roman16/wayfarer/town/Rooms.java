package io.github.roman16.wayfarer.town;

import static io.github.roman16.wayfarer.town.Room.BACK;
import static io.github.roman16.wayfarer.town.Room.FRONT;
import static io.github.roman16.wayfarer.town.Room.LEFT;
import static io.github.roman16.wayfarer.town.Room.RIGHT;
import static io.github.roman16.wayfarer.town.Room.log;
import static io.github.roman16.wayfarer.town.Streets.slab;
import static io.github.roman16.wayfarer.town.Streets.stair;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.town.Room.Look;
import io.github.roman16.wayfarer.town.TableSettingBlock.Food;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;

final class Rooms {
    private Rooms() {}

    static void guards(Room r) {
        Look look = new Look(Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_PLANKS, Blocks.SPRUCE_DOOR, Blocks.STONE_BRICKS);
        r.shell(look);
        r.front(look, 1, -1);
        r.set(-2, 2, 3, Blocks.IRON_BARS);
        r.table(-1, 1, 3, Blocks.OAK_STAIRS, Blocks.OAK_SLAB);
        r.chair(-1, 2, Blocks.SPRUCE_STAIRS, FRONT);
        r.chair(0, 4, Blocks.SPRUCE_STAIRS, BACK);
        r.setting(-1, 2, 3, FRONT, Food.BREAD);
        r.setting(1, 2, 3, BACK, Food.EMPTY);
        r.bed(-2, 6, Blocks.BROWN_BED, BACK);
        r.bed(2, 6, Blocks.BROWN_BED, BACK);
        r.barrel(0, 1, 7, FRONT, "guards");
        r.set(0, 2, 7, Blocks.TARGET);
        r.lamp(0, 4, 5, true);
        r.bracket(2);
    }

    static void lampStore(Room r) {
        Look look = new Look(Blocks.STONE_BRICKS, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.OAK_DOOR, Blocks.SPRUCE_PLANKS);
        r.shell(look);
        r.front(look, -1, 1);
        for (int d : new int[] {2, 4, 6}) {
            for (int a : new int[] {-2, 2}) {
                r.set(a, 1, d, stair(Blocks.SPRUCE_STAIRS, a < 0 ? LEFT : RIGHT, true));
                r.set(a, 3, d, slab(Blocks.SPRUCE_SLAB, true));
                if (Brush.mix(a, d, 3, 3) != 0) {
                    r.lamp(a, 2, d, false);
                }
            }
        }
        r.set(0, 1, 6, Blocks.CARTOGRAPHY_TABLE);
        r.barrel(1, 1, 6, FRONT, "lamps");
        r.set(-1, 1, 6, Blocks.SPRUCE_FENCE);
        r.bracket(0);
    }

    static void smithy(Room r) {
        Look look = new Look(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_DOOR, Blocks.COBBLESTONE);
        r.shell(look);
        r.front(look, 0);
        r.open(-3, 3, look);
        r.fill(-2, 1, 8, 2, 1, 7, Blocks.BRICKS);
        r.fill(-2, 2, 8, 2, 6, 8, Blocks.BRICKS);
        r.set(-1, 1, 7, Blocks.BLAST_FURNACE, FRONT);
        r.set(1, 1, 7, Blocks.BLAST_FURNACE, FRONT);
        r.set(0, 1, 7, Blocks.COAL_BLOCK);
        r.set(0, 2, 8, Blocks.AIR);
        r.set(-2, 4, 7, stair(Blocks.BRICK_STAIRS, BACK, true));
        r.set(2, 4, 7, stair(Blocks.BRICK_STAIRS, BACK, true));
        r.set(-1, 4, 7, stair(Blocks.BRICK_STAIRS, BACK, true));
        r.set(0, 4, 7, stair(Blocks.BRICK_STAIRS, BACK, true));
        r.set(1, 4, 7, stair(Blocks.BRICK_STAIRS, BACK, true));
        r.set(0, 1, 4, Blocks.DAMAGED_ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, RIGHT));
        r.set(3, 1, 5, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        r.set(-4, 1, 3, Blocks.GRINDSTONE, RIGHT);
        r.set(-5, 1, 5, Blocks.SMITHING_TABLE);
        r.chest(-5, 6, RIGHT, "smithy");
        r.barrel(5, 1, 7, LEFT, "coal");
        r.set(5, 1, 6, Blocks.IRON_BLOCK);
        r.set(5, 1, 3, Blocks.OAK_FENCE);
        r.set(5, 2, 3, Blocks.OAK_PRESSURE_PLATE);
        r.set(-5, 2, 3, Blocks.CHAIN);
        r.set(-5, 1, 3, Blocks.OAK_FENCE);
        r.set(4, 6, 4, Blocks.CHAIN);
        r.set(4, 5, 4, Blocks.CHAIN);
        r.set(-3, 6, 2, Blocks.CHAIN);
        r.lamp(-3, 5, 2, true);
        r.hang(3, 2);
        r.lamp(-5, 2, 5, false);
    }

    static void coal(Room r) {
        r.fill(-1, 1, 1, 1, 3, 3, Blocks.AIR);
        r.fill(-1, 1, 0, 1, 3, 0, Blocks.AIR);
        r.fill(-1, 1, 3, 1, 1, 3, Blocks.COAL_BLOCK);
        r.set(0, 2, 3, Blocks.COAL_BLOCK);
        r.set(1, 1, 2, Blocks.COAL_BLOCK);
        r.set(-1, 1, 2, Blocks.COARSE_DIRT);
        r.set(-2, 3, 0, Blocks.STRIPPED_OAK_LOG);
        r.set(2, 3, 0, Blocks.STRIPPED_OAK_LOG);
        for (int a = -2; a <= 2; a++) {
            r.set(a, 4, 0, log(Blocks.STRIPPED_OAK_LOG, Direction.Axis.X));
        }
    }

    static void stable(Room r) {
        Look look = new Look(Blocks.COBBLESTONE, Blocks.SPRUCE_PLANKS, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_DOOR, Blocks.COARSE_DIRT);
        r.shell(look);
        r.front(look, 0);
        r.open(-6, -2, look);
        r.open(2, 6, look);
        for (int a = -6; a <= 6; a += 3) {
            r.fill(a, 1, 5, a, 1, 7, Blocks.OAK_FENCE);
            r.set(a, 2, 5, Blocks.OAK_FENCE);
            r.set(a, 1, 4, Blocks.OAK_LOG);
            r.set(a, 2, 4, Blocks.OAK_LOG);
            r.set(a, 3, 4, Blocks.OAK_LOG);
        }
        for (int a = -5; a <= 5; a += 3) {
            boolean ajar = a == -2;
            r.set(a, 1, 4, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, FRONT).setValue(FenceGateBlock.OPEN, ajar));
            r.set(a + 1, 1, 4, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, FRONT).setValue(FenceGateBlock.OPEN, ajar));
            r.set(a, 1, 7, Blocks.HAY_BLOCK);
            r.set(a + 1, 1, 7, Blocks.CAULDRON);
        }
        r.set(-7, 1, 2, Blocks.HAY_BLOCK);
        r.set(-7, 2, 2, Blocks.HAY_BLOCK);
        r.set(-7, 1, 3, Blocks.HAY_BLOCK);
        r.set(7, 1, 1, Blocks.COMPOSTER);
        r.barrel(7, 1, 3, Direction.UP, "stable");
        r.hang(-4, 2);
        r.hang(4, 2);
        r.set(0, 1, 1, Blocks.HAY_BLOCK);
    }

    static void inn(Room r) {
        Look look = new Look(Blocks.STONE_BRICKS, Blocks.CALCITE, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_DOOR, Blocks.SPRUCE_PLANKS);
        r.shell(look);
        r.front(look, 6, -4, 3);
        r.door(-6, Blocks.DARK_OAK_DOOR, true);
        r.door(6, Blocks.DARK_OAK_DOOR, true);
        r.set(-6, 3, 0, Blocks.CALCITE);
        for (int a = -5; a <= 4; a++) {
            r.set(a, 1, 8, a == -5 ? Blocks.BARREL.defaultBlockState() : stair(Blocks.DARK_OAK_STAIRS, FRONT, true));
            if (Math.floorMod(a, 3) == 1) {
                r.set(a, 1, 7, Blocks.SPRUCE_FENCE);
                r.set(a, 2, 7, Blocks.SPRUCE_PRESSURE_PLATE);
            }
        }
        for (int a = -5; a <= 4; a++) {
            if (Math.floorMod(a, 4) == 3) {
                r.set(a, 1, 10, Blocks.BREWING_STAND);
            } else {
                r.barrel(a, 1, 10, FRONT, "inn");
            }
            r.set(a, 3, 10, slab(Blocks.SPRUCE_SLAB, false));
        }
        r.set(-3, 4, 10, Blocks.DECORATED_POT);
        r.set(1, 4, 10, Blocks.DECORATED_POT);
        r.set(2, 4, 10, Blocks.POTTED_FERN);
        r.setting(-2, 2, 8, FRONT, Food.EMPTY);
        r.setting(1, 2, 8, FRONT, Food.STEW);
        r.lamp(3, 2, 8, false);
        r.set(6, 1, 10, Blocks.SMOKER, FRONT);
        r.set(7, 1, 10, Blocks.FURNACE, FRONT);
        r.set(7, 1, 9, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        innTable(r, -5, 4, Food.STEW);
        innTable(r, 5, 3, Food.BREAD);
        r.set(-7, 1, 1, Blocks.POTTED_FERN);
        r.set(-7, 1, 4, Blocks.NOTE_BLOCK);
        r.hang(-5, 3);
        r.hang(5, 5);
        r.hang(0, 6);
        r.bracket(5);
        r.bracket(-5);
        for (int a = -1; a <= 1; a++) {
            r.set(a, 5, -1, Blocks.SPRUCE_PLANKS);
        }
        r.sign(0, 5, -2, FRONT, "inn.1", "inn.2");
    }

    private static void innTable(Room r, int a, int d, Food food) {
        r.set(a, 1, d, stair(Blocks.SPRUCE_STAIRS, LEFT, true));
        r.set(a + 1, 1, d, stair(Blocks.SPRUCE_STAIRS, RIGHT, true));
        r.chair(a, d - 1, Blocks.DARK_OAK_STAIRS, FRONT);
        r.chair(a + 1, d + 1, Blocks.DARK_OAK_STAIRS, BACK);
        r.setting(a, 2, d, FRONT, food);
        r.setting(a + 1, 2, d, BACK, Food.EMPTY);
    }

    static void bakery(Room r) {
        Look look = new Look(Blocks.COBBLESTONE, Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_DOOR, Blocks.BRICKS);
        r.shell(look);
        r.front(look, -2, 1, 3);
        r.awning(Blocks.SPRUCE_SLAB, Blocks.SPRUCE_STAIRS);
        r.fill(-1, 1, 7, 3, 4, 7, Blocks.BRICKS);
        r.set(0, 1, 6, Blocks.SMOKER, FRONT);
        r.set(2, 1, 6, Blocks.SMOKER, FRONT);
        r.set(1, 1, 6, Blocks.BRICKS);
        r.set(0, 2, 6, slab(Blocks.BRICK_SLAB, false));
        r.set(1, 2, 6, slab(Blocks.BRICK_SLAB, false));
        r.set(2, 2, 6, slab(Blocks.BRICK_SLAB, false));
        for (int a = -1; a <= 3; a++) {
            r.set(a, 1, 2, stair(Blocks.OAK_STAIRS, FRONT, true));
        }
        r.setting(0, 2, 2, FRONT, Food.BREAD);
        r.setting(2, 2, 2, FRONT, Food.BREAD);
        r.setting(3, 2, 2, FRONT, Food.BREAD);
        r.set(-3, 1, 5, Blocks.HAY_BLOCK);
        r.barrel(-3, 1, 6, FRONT, "bakery");
        r.barrel(-3, 2, 6, FRONT, "bakery");
        r.set(-3, 1, 4, Blocks.CAULDRON);
        r.table(-1, 1, 4, Blocks.OAK_STAIRS, Blocks.OAK_SLAB);
        r.setting(1, 2, 4, BACK, Food.BREAD);
        r.lamp(0, 4, 4, true);
    }

    static void carpenter(Room r) {
        Look look = new Look(Blocks.MUD_BRICKS, Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_DOOR, Blocks.OAK_PLANKS);
        r.shell(look);
        r.front(look, -2, 1);
        r.set(-1, 1, 5, Blocks.CRAFTING_TABLE);
        r.set(0, 1, 5, stair(Blocks.SPRUCE_STAIRS, LEFT, true));
        r.set(1, 1, 5, stair(Blocks.SPRUCE_STAIRS, RIGHT, true));
        r.set(1, 2, 5, Blocks.OAK_PRESSURE_PLATE);
        r.set(-3, 1, 2, Blocks.STONECUTTER, RIGHT);
        r.set(-3, 1, 4, log(Blocks.OAK_LOG, Direction.Axis.Z));
        r.set(-3, 1, 5, log(Blocks.OAK_LOG, Direction.Axis.Z));
        r.set(-3, 1, 6, log(Blocks.OAK_LOG, Direction.Axis.Z));
        r.set(-3, 2, 5, log(Blocks.STRIPPED_OAK_LOG, Direction.Axis.Z));
        r.set(-3, 2, 4, log(Blocks.STRIPPED_OAK_LOG, Direction.Axis.Z));
        r.barrel(-2, 1, 8, FRONT, "carpenter");
        r.set(0, 1, 8, stair(Blocks.OAK_STAIRS, BACK, false));
        r.set(1, 1, 8, stair(Blocks.OAK_STAIRS, BACK, false));
        r.set(-2, 1, 1, Blocks.AIR);
        r.hang(-1, 3);
        r.lamp(-1, 2, 5, false);
        r.bracket(-1);
    }

    static void widow(Room r) {
        Look look = new Look(Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_DOOR, Blocks.OAK_PLANKS);
        r.shell(look);
        r.front(look, 1, -1);
        r.table(-1, -1, 3, Blocks.OAK_STAIRS, Blocks.OAK_SLAB);
        r.chair(-1, 2, Blocks.OAK_STAIRS, FRONT);
        r.chair(-1, 4, Blocks.OAK_STAIRS, BACK);
        r.setting(-1, 2, 3, FRONT, Food.STEW);
        r.bed(2, 4, Blocks.GRAY_BED, BACK);
        r.set(-2, 1, 5, Blocks.FURNACE, FRONT);
        r.barrel(-1, 1, 5, FRONT, "home");
        r.set(0, 1, 5, Blocks.POTTED_DEAD_BUSH);
        r.lamp(0, 4, 3, true);
    }

    static void school(Room r) {
        Look look = new Look(Blocks.STONE_BRICKS, Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_PLANKS, Blocks.SPRUCE_DOOR, Blocks.OAK_PLANKS);
        r.shell(look);
        r.front(look, -4, -1, 2, 5);
        for (int d : new int[] {2, 4, 6}) {
            for (int a = -5; a <= 5; a++) {
                if (a == 0 || Math.floorMod(a, 3) == 0) {
                    continue;
                }
                r.set(a, 1, d + 1, slab(Blocks.OAK_SLAB, true));
                r.set(a, 1, d, stair(Blocks.OAK_STAIRS, FRONT, false));
            }
        }
        r.set(-4, 2, 3, Blocks.BLACK_CARPET);
        r.set(-1, 2, 5, Blocks.BROWN_CARPET);
        r.fill(-4, 1, 10, 4, 1, 10, Blocks.STRIPPED_OAK_WOOD);
        r.fill(-3, 2, 11, 3, 4, 11, Blocks.BLACK_CONCRETE);
        r.sign(-2, 3, 10, FRONT, "school.1", "school.2", "school.3");
        r.set(-5, 1, 9, Blocks.LECTERN, FRONT);
        r.set(-6, 1, 8, Blocks.BOOKSHELF);
        r.set(-6, 2, 8, Blocks.BOOKSHELF);
        r.set(-6, 1, 7, Blocks.CHISELED_BOOKSHELF, RIGHT);
        r.barrel(-6, 1, 6, RIGHT, "school");
        r.hang(-3, 4);
        r.hang(3, 2);
        r.lamp(-4, 2, 10, false);
        r.bracket(-3);
    }

    static void doctor(Room r) {
        Look look = new Look(Blocks.STONE_BRICKS, Blocks.CALCITE, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_DOOR, Blocks.STONE_BRICKS);
        r.shell(look);
        r.front(look, 1, -1);
        r.bed(-2, 3, Blocks.WHITE_BED, BACK);
        r.bed(-2, 6, Blocks.WHITE_BED, BACK);
        r.set(2, 1, 4, stair(Blocks.SPRUCE_STAIRS, RIGHT, true));
        r.set(2, 1, 5, Blocks.BREWING_STAND);
        r.set(2, 1, 6, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1));
        r.set(2, 2, 4, Blocks.POTTED_RED_MUSHROOM);
        r.set(2, 3, 5, slab(Blocks.SPRUCE_SLAB, false));
        r.set(2, 4, 5, Blocks.DECORATED_POT);
        r.set(2, 3, 6, slab(Blocks.SPRUCE_SLAB, false));
        r.set(2, 4, 6, Blocks.POTTED_AZALEA);
        r.chest(1, 7, FRONT, "doctor");
        r.chair(-1, 3, Blocks.SPRUCE_STAIRS, RIGHT);
        r.lamp(0, 4, 4, true);
    }

    static void weaver(Room r) {
        Look look = new Look(Blocks.MUD_BRICKS, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_DOOR, Blocks.SPRUCE_PLANKS);
        r.shell(look);
        r.front(look, -1, 1);
        r.set(-2, 1, 5, Blocks.LOOM, RIGHT);
        r.set(-2, 1, 4, Blocks.LOOM, RIGHT);
        r.chair(-1, 5, Blocks.SPRUCE_STAIRS, RIGHT);
        Block[] cloth = {Blocks.RED_WOOL, Blocks.LIGHT_BLUE_WOOL, Blocks.YELLOW_WOOL, Blocks.GREEN_WOOL, Blocks.WHITE_WOOL};
        for (int each = 0; each < cloth.length; each++) {
            r.set(2, 1 + each % 3, 3 + each / 3 + (each % 2), cloth[each]);
        }
        r.set(2, 1, 5, Blocks.WHITE_WOOL);
        r.set(2, 1, 4, Blocks.BROWN_WOOL);
        r.set(2, 1, 3, Blocks.WHITE_WOOL);
        r.rug(-1, 2, 1, 3, Blocks.RED_CARPET, Blocks.RED_CARPET);
        r.barrel(0, 1, 6, FRONT, "weaver");
        r.set(0, 4, 5, Blocks.CHAIN);
        r.hang(0, 4);
        r.bracket(0);
    }

    static void minersHome(Room r) {
        Look look = new Look(Blocks.COBBLESTONE, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_PLANKS);
        r.shell(look);
        r.front(look, 2, -1);
        r.table(-2, 0, 3, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB);
        r.chair(-2, 2, Blocks.OAK_STAIRS, FRONT);
        r.chair(0, 2, Blocks.OAK_STAIRS, FRONT);
        r.chair(-1, 4, Blocks.OAK_STAIRS, BACK);
        r.setting(-2, 2, 3, FRONT, Food.STEW);
        r.setting(0, 2, 3, FRONT, Food.STEW);
        r.setting(-1, 2, 3, BACK, Food.BREAD);
        r.bed(3, 5, Blocks.GREEN_BED, BACK);
        r.bed(1, 5, Blocks.GREEN_BED, BACK);
        r.set(-3, 1, 6, Blocks.SMOKER, FRONT);
        r.set(-2, 1, 6, Blocks.CRAFTING_TABLE);
        r.chest(-1, 6, FRONT, "miner");
        r.lamp(-1, 4, 3, true);
    }

    static void twoFloors(Room up, Room down, int pitch) {
        Look look = new Look(Blocks.STONE_BRICKS, Blocks.CALCITE, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_PLANKS);
        down.shell(look);
        down.front(look, 3, -1);
        down.door(3, Blocks.DARK_OAK_DOOR, true);
        up.shell(look);
        up.front(look, -3, 0, 3);
        up.door(-3, Blocks.DARK_OAK_DOOR, true);
        for (int step = 0; step < pitch; step++) {
            int d = 9 - (step < 8 ? step : 7);
            int a = step < 8 ? 5 : 5 - (step - 7);
            for (int wide = 0; wide < 2; wide++) {
                int atA = step < 8 ? a - wide : a;
                int atD = step < 8 ? d : d + wide;
                for (int over = 1; over <= 4; over++) {
                    up.set(atA, over - step, atD, Blocks.AIR);
                }
                up.set(atA, -step, atD, stair(Blocks.DARK_OAK_STAIRS, step < 8 ? BACK : RIGHT, false));
                for (int below = step + 1; below < pitch; below++) {
                    up.set(atA, -below, atD, below == step + 1 ? Blocks.DARK_OAK_PLANKS : below == pitch - 1 ? Blocks.STONE_BRICKS : Blocks.CALCITE);
                }
            }
        }
        for (int d = 3; d <= 9; d++) {
            for (int u = down.tall + 2; u < pitch; u++) {
                down.set(6, u, d, Blocks.STONE_BRICKS);
                down.set(3, u, d, d < 4 ? Blocks.AIR : Blocks.STONE_BRICKS);
            }
        }
        for (int d = 4; d <= 8; d++) {
            up.set(3, 1, d, Blocks.DARK_OAK_FENCE);
        }
        up.set(3, 1, 9, Blocks.AIR);
        up.set(4, 1, 4, Blocks.DARK_OAK_FENCE);
        up.set(5, 1, 4, Blocks.DARK_OAK_FENCE);
        up.bed(-5, 8, Blocks.BLUE_BED, BACK);
        up.bed(-3, 8, Blocks.BLUE_BED, BACK);
        up.set(-4, 1, 9, Blocks.BARREL);
        up.chest(-1, 9, FRONT, "home");
        up.rug(-4, 3, -1, 5, Blocks.LIGHT_BLUE_CARPET, Blocks.BLUE_CARPET);
        up.set(1, 1, 9, Blocks.BOOKSHELF);
        up.hang(-2, 4);
        up.hang(2, 7);
        up.bracket(-2);
        down.table(-3, 0, 5, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB);
        for (int a = -3; a <= 0; a += 3) {
            down.chair(a, 4, Blocks.SPRUCE_STAIRS, FRONT);
            down.chair(a, 6, Blocks.SPRUCE_STAIRS, BACK);
            down.setting(a, 2, 5, FRONT, a == 0 ? Food.EMPTY : Food.STEW);
        }
        down.set(-5, 1, 9, Blocks.SMOKER, FRONT);
        down.set(-4, 1, 9, Blocks.CAULDRON);
        down.barrel(-3, 1, 9, FRONT, "home");
        down.set(-5, 1, 7, Blocks.DARK_OAK_FENCE);
        down.hang(-1, 5);
        down.bracket(2);
    }

    static void townHall(Room r) {
        Look look = new Look(Blocks.CHISELED_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_DOOR, Blocks.POLISHED_ANDESITE);
        r.shell(look);
        r.front(look, 1, -5, 5);
        r.door(0, Blocks.DARK_OAK_DOOR, false);
        r.set(0, 3, 0, Blocks.STONE_BRICKS);
        for (int d = 3; d <= 9; d += 3) {
            for (int a : new int[] {-5, 5}) {
                for (int u = 1; u <= r.tall; u++) {
                    r.set(a, u, d, u == 1 || u == r.tall ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICK_WALL);
                }
            }
        }
        for (int d = 2; d <= 8; d++) {
            r.set(0, 1, d, Blocks.RED_CARPET);
        }
        for (int d : new int[] {3, 5, 7}) {
            for (int a : new int[] {-3, -2, 2, 3}) {
                r.chair(a, d, Blocks.DARK_OAK_STAIRS, FRONT);
            }
        }
        r.fill(-4, 1, 10, 4, 1, 11, Blocks.POLISHED_ANDESITE);
        for (int a = -3; a <= 3; a++) {
            r.set(a, 2, 10, a == 0 ? Blocks.LECTERN.defaultBlockState() : stair(Blocks.DARK_OAK_STAIRS, FRONT, true));
            r.set(a, 2, 11, stair(Blocks.SPRUCE_STAIRS, BACK, false));
        }
        for (int a : new int[] {-6, 6}) {
            r.set(a, 1, 11, Blocks.CHISELED_BOOKSHELF, FRONT);
            r.set(a, 2, 11, Blocks.CHISELED_BOOKSHELF, FRONT);
            r.set(a, 1, 10, Blocks.BOOKSHELF);
        }
        r.chest(7, 5, LEFT, "town_hall");
        r.set(-7, 1, 5, Blocks.BELL);
        r.hang(0, 5);
        r.hang(-3, 9);
        r.hang(3, 9);
        r.bracket(2);
        r.bracket(-2);
    }

    static void blueDoor(Room r) {
        Look look = new Look(Blocks.COBBLESTONE, Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_PLANKS, Things.BLUE_DOOR.get(), Blocks.OAK_PLANKS);
        r.shell(look);
        r.front(look, 0, -2, 2);
        r.table(-2, 1, 4, Blocks.OAK_STAIRS, Blocks.OAK_SLAB);
        r.chair(-2, 3, Blocks.SPRUCE_STAIRS, FRONT);
        r.chair(1, 3, Blocks.SPRUCE_STAIRS, FRONT);
        r.chair(-1, 5, Blocks.SPRUCE_STAIRS, BACK);
        r.set(1, 1, 5, slab(Blocks.SPRUCE_SLAB, false));
        r.setting(-2, 2, 4, FRONT, Food.STEW);
        r.setting(-1, 2, 4, BACK, Food.STEW);
        r.setting(1, 2, 4, BACK, Food.EMPTY);
        r.set(0, 2, 4, Things.LITTLE_HORSE.get(), FRONT);
        r.bed(-3, 6, Blocks.YELLOW_BED, BACK);
        r.bed(-1, 6, Blocks.YELLOW_BED, BACK);
        r.bed(3, 6, Blocks.WHITE_BED, BACK);
        r.set(3, 1, 4, Blocks.SMOKER, LEFT);
        r.set(3, 1, 3, Blocks.CAULDRON);
        r.barrel(1, 1, 7, FRONT, "blue_door");
        r.set(-3, 1, 2, Blocks.POTTED_OXEYE_DAISY);
        r.lamp(0, 4, 4, true);
        r.bracket(1);
    }

    static void bigFamily(Room r) {
        Look look = new Look(Blocks.STONE_BRICKS, Blocks.OAK_PLANKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_PLANKS);
        r.shell(look);
        r.front(look, -2, 1);
        for (int d = 3; d <= 6; d++) {
            r.set(0, 1, d, slab(Blocks.SPRUCE_SLAB, true));
            r.chair(-1, d, Blocks.OAK_STAIRS, LEFT);
            r.chair(1, d, Blocks.OAK_STAIRS, RIGHT);
            r.setting(0, 2, d, d % 2 == 0 ? LEFT : RIGHT, d == 5 ? Food.BREAD : Food.STEW);
        }
        r.bed(-3, 7, Blocks.RED_BED, BACK);
        r.bed(-2, 7, Blocks.ORANGE_BED, BACK);
        r.bed(2, 7, Blocks.LIME_BED, BACK);
        r.bed(3, 7, Blocks.PINK_BED, BACK);
        r.set(3, 1, 2, Blocks.SMOKER, LEFT);
        r.set(3, 1, 3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        r.barrel(0, 1, 8, FRONT, "home");
        r.lamp(0, 4, 4, true);
        r.bracket(-1);
    }

    static void cobbler(Room r) {
        Look look = new Look(Blocks.COBBLESTONE, Blocks.BRICKS, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_DOOR, Blocks.OAK_PLANKS);
        r.shell(look);
        r.front(look, -1, 1);
        r.set(2, 1, 3, stair(Blocks.OAK_STAIRS, RIGHT, true));
        r.set(2, 1, 4, stair(Blocks.OAK_STAIRS, RIGHT, true));
        r.chair(1, 3, Blocks.SPRUCE_STAIRS, LEFT);
        r.set(2, 2, 4, Blocks.BROWN_CARPET);
        r.set(-2, 1, 4, Blocks.BROWN_WOOL);
        r.set(-2, 2, 4, Blocks.BROWN_WOOL);
        r.barrel(-1, 1, 5, FRONT, "cobbler");
        r.barrel(0, 1, 5, FRONT, "cobbler");
        r.lamp(0, 4, 3, true);
    }

    static void oldestHome(Room r, Block door) {
        Look look = new Look(Blocks.COBBLED_DEEPSLATE, Blocks.TUFF_BRICKS, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, door, Blocks.DARK_OAK_PLANKS);
        r.shell(look);
        r.door(0, door, true);
        r.table(-1, 0, 3, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB);
        r.chair(-1, 4, Blocks.DARK_OAK_STAIRS, BACK);
        r.setting(-1, 2, 3, BACK, Food.BREAD);
        r.bed(2, 5, Blocks.BLACK_BED, BACK);
        r.set(-2, 1, 6, Blocks.DECORATED_POT);
        r.barrel(-1, 1, 6, FRONT, "home");
        r.set(2, 1, 2, Blocks.SPRUCE_FENCE);
        r.lamp(2, 2, 2, false);
    }

    static void oldHearth(Room r, Block door) {
        Look look = new Look(Blocks.POLISHED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, door, Blocks.COBBLED_DEEPSLATE);
        r.shell(look);
        r.door(0, door, false);
        r.fill(-1, 1, 6, 1, 3, 6, Blocks.BRICKS);
        r.set(0, 1, 6, Blocks.FURNACE, FRONT);
        r.chair(-1, 4, Blocks.SPRUCE_STAIRS, FRONT);
        r.chair(1, 4, Blocks.SPRUCE_STAIRS, FRONT);
        r.set(0, 1, 4, slab(Blocks.SPRUCE_SLAB, true));
        r.setting(0, 2, 4, FRONT, Food.EMPTY);
        r.set(-2, 1, 2, Blocks.CHISELED_BOOKSHELF, RIGHT);
        r.barrel(2, 1, 2, LEFT, "miner");
        r.lamp(0, 3, 2, true);
    }

    static void mushrooms(Room r) {
        Look look = new Look(Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.TUFF, Blocks.DARK_OAK_DOOR, Blocks.DEEPSLATE_BRICKS);
        r.shell(look);
        r.door(2, Blocks.DARK_OAK_DOOR, true);
        r.door(-3, 1, r.deep, Blocks.DARK_OAK_DOOR, BACK, true);
        for (int a = -6; a <= 6; a++) {
            for (int d = 2; d <= 12; d++) {
                boolean path = a == 2 || a == -3 || d == 2 || d == 12 || d == 7;
                if (path) {
                    continue;
                }
                int mix = Brush.mix(a, d, 5, 9);
                r.set(a, 0, d, mix < 5 ? Blocks.MYCELIUM : Blocks.PODZOL);
                if (mix < 5) {
                    r.set(a, 1, d, mix < 3 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM);
                }
            }
        }
        for (int[] cap : new int[][] {{0, 5}, {-5, 10}, {5, 9}}) {
            r.set(cap[0], 1, cap[1], Blocks.MUSHROOM_STEM);
            r.set(cap[0], 2, cap[1], Blocks.MUSHROOM_STEM);
            r.fill(cap[0] - 1, 3, cap[1] - 1, cap[0] + 1, 3, cap[1] + 1, cap[0] == 0 ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK);
        }
        r.set(-6, 1, 2, Blocks.COMPOSTER);
        r.barrel(-5, 1, 2, FRONT, "mushrooms");
        r.set(5, 1, 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        r.hang(2, 7);
        r.hang(-3, 7);
    }

    static void cistern(Room r) {
        Look look = new Look(Blocks.DEEPSLATE_BRICKS, Blocks.TUFF_BRICKS, Blocks.POLISHED_DEEPSLATE, Blocks.TUFF, Blocks.DARK_OAK_DOOR, Blocks.DEEPSLATE_BRICKS);
        r.shell(look);
        r.fill(-1, 1, 0, 1, 3, 0, Blocks.AIR);
        r.fill(-4, -1, 3, 4, -1, 11, Blocks.DEEPSLATE_BRICKS);
        r.fill(-3, 0, 4, 3, 0, 10, Blocks.WATER);
        for (int a : new int[] {-2, 2}) {
            for (int d : new int[] {5, 9}) {
                r.fill(a, 0, d, a, r.tall, d, Blocks.POLISHED_DEEPSLATE);
                r.set(a, 0, d, Blocks.CHISELED_DEEPSLATE);
            }
        }
        r.set(-4, 1, 2, Blocks.CAULDRON);
        r.set(4, 1, 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        r.set(0, 1, 11, Blocks.CHISELED_DEEPSLATE);
        r.lamp(0, 2, 11, false);
        r.hang(0, 3);
    }

    static void store(Room r) {
        Look look = new Look(Blocks.DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE, Blocks.DARK_OAK_LOG, Blocks.DEEPSLATE_TILES, Blocks.DARK_OAK_DOOR, Blocks.DEEPSLATE_TILES);
        r.shell(look);
        r.door(0, Blocks.DARK_OAK_DOOR, false);
        for (int d = 2; d <= 7; d++) {
            for (int a : new int[] {-3, 3}) {
                if (d % 3 == 0) {
                    r.barrel(a, 1, d, a < 0 ? RIGHT : LEFT, "store");
                    r.set(a, 2, d, Blocks.BARREL);
                } else {
                    r.set(a, 1, d, d % 2 == 0 ? Blocks.HAY_BLOCK : Blocks.DECORATED_POT);
                }
            }
        }
        r.chest(0, 8, FRONT, "store");
        r.set(-1, 1, 8, Blocks.STRIPPED_OAK_LOG);
        r.set(1, 1, 8, Blocks.RAW_IRON_BLOCK);
        r.hang(0, 4);
    }

    static void foreman(Room r) {
        Look look = new Look(Blocks.POLISHED_DEEPSLATE, Blocks.DARK_OAK_PLANKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_PLANKS);
        r.shell(look);
        r.door(0, Blocks.DARK_OAK_DOOR, true);
        r.table(-1, 1, 5, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB);
        r.chair(0, 6, Blocks.DARK_OAK_STAIRS, BACK);
        r.setting(1, 2, 5, BACK, Food.EMPTY);
        r.lamp(-1, 2, 5, false);
        r.set(-3, 1, 3, Blocks.CARTOGRAPHY_TABLE);
        r.set(-3, 1, 4, Blocks.CHISELED_BOOKSHELF, RIGHT);
        r.set(-3, 2, 4, Blocks.BOOKSHELF);
        r.chest(3, 6, LEFT, "foreman");
        r.rug(-1, 2, 1, 3, Blocks.GRAY_CARPET, Blocks.GRAY_CARPET);
        r.bed(3, 3, Blocks.BROWN_BED, BACK);
        for (int u = 1; u <= 3; u++) {
            r.set(3, u, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, BACK));
        }
        r.set(-3, 0, 6, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 0));
        r.set(-3, 1, 6, Blocks.DEAD_BUSH);
    }
}
