package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.castle.House.Use;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Houses {
    private static final int FOOTING = 3;
    private static final Look[][] LOOKS = {
            {new Look(Blocks.CALCITE, Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_LOG, Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS, Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB, Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.DARK_OAK_DOOR, Blocks.STONE_BRICKS),
                    new Look(Blocks.WHITE_TERRACOTTA, Blocks.CALCITE, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS, Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB, Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.SPRUCE_DOOR, Blocks.STONE_BRICKS)},
            {new Look(Blocks.CALCITE, Blocks.DIORITE, Blocks.SPRUCE_LOG, Blocks.WAXED_WEATHERED_CUT_COPPER_STAIRS, Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB, Blocks.WAXED_WEATHERED_CUT_COPPER, Blocks.SPRUCE_DOOR, Blocks.STONE_BRICKS),
                    new Look(Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.CALCITE, Blocks.DARK_OAK_LOG, Blocks.WAXED_WEATHERED_CUT_COPPER_STAIRS, Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB, Blocks.WAXED_WEATHERED_CUT_COPPER, Blocks.DARK_OAK_DOOR, Blocks.ANDESITE)},
            {new Look(Blocks.WHITE_TERRACOTTA, Blocks.CALCITE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.WAXED_EXPOSED_CUT_COPPER_STAIRS, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB, Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.SPRUCE_DOOR, Blocks.ANDESITE),
                    new Look(Blocks.PINK_TERRACOTTA, Blocks.CALCITE, Blocks.DARK_OAK_LOG, Blocks.WAXED_EXPOSED_CUT_COPPER_STAIRS, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB, Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.DARK_OAK_DOOR, Blocks.COBBLESTONE),
                    new Look(Blocks.MUD_BRICKS, Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.WAXED_EXPOSED_CUT_COPPER_STAIRS, Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB, Blocks.WAXED_EXPOSED_CUT_COPPER, Blocks.SPRUCE_DOOR, Blocks.COBBLESTONE)},
            {new Look(Blocks.CALCITE, Blocks.YELLOW_TERRACOTTA, Blocks.DARK_OAK_LOG, Blocks.WAXED_CUT_COPPER_STAIRS, Blocks.WAXED_CUT_COPPER_SLAB, Blocks.WAXED_CUT_COPPER, Blocks.DARK_OAK_DOOR, Blocks.COBBLESTONE),
                    new Look(Blocks.BIRCH_PLANKS, Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.WAXED_CUT_COPPER_STAIRS, Blocks.WAXED_CUT_COPPER_SLAB, Blocks.WAXED_CUT_COPPER, Blocks.SPRUCE_DOOR, Blocks.COBBLESTONE),
                    new Look(Blocks.WHITE_TERRACOTTA, Blocks.MUD_BRICKS, Blocks.SPRUCE_LOG, Blocks.WAXED_CUT_COPPER_STAIRS, Blocks.WAXED_CUT_COPPER_SLAB, Blocks.WAXED_CUT_COPPER, Blocks.SPRUCE_DOOR, Blocks.ANDESITE)}};
    private static final Block[] AWNINGS = {Blocks.RED_WOOL, Blocks.CYAN_WOOL, Blocks.YELLOW_WOOL, Blocks.GREEN_WOOL, Blocks.PURPLE_WOOL};
    private static final Block[] BEDS = {Blocks.CYAN_BED, Blocks.RED_BED, Blocks.YELLOW_BED, Blocks.GREEN_BED, Blocks.PURPLE_BED, Blocks.BLUE_BED, Blocks.ORANGE_BED};
    private static final Block[] FLOWERS = {Blocks.POTTED_RED_TULIP, Blocks.POTTED_OXEYE_DAISY, Blocks.POTTED_CORNFLOWER, Blocks.POTTED_PINK_TULIP, Blocks.POTTED_ALLIUM};
    private static final Block[] RUGS = {Blocks.CYAN_CARPET, Blocks.RED_CARPET, Blocks.YELLOW_CARPET, Blocks.GREEN_CARPET, Blocks.PURPLE_CARPET, Blocks.WHITE_CARPET};
    private static final Block[] TOOLS = {Blocks.LOOM, Blocks.CARTOGRAPHY_TABLE, Blocks.BOOKSHELF, Blocks.FLETCHING_TABLE, Blocks.COMPOSTER, Blocks.STONECUTTER, Blocks.CAULDRON, Blocks.CRAFTING_TABLE, Blocks.SMITHING_TABLE, Blocks.NOTE_BLOCK, Blocks.DECORATED_POT, Blocks.GRINDSTONE};

    private Houses() {}

    private record Look(Block wall, Block second, Block post, Block stairs, Block slab, Block ridge, Block door, Block base) {}

    private static Look look(House house) {
        Look[] looks = LOOKS[house.ring() - 1];
        return looks[house.kind() / 31 % looks.length];
    }

    static BlockState beam(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    static BlockState lantern() {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    static BlockState turned(Block block, Direction looks) {
        BlockState state = block.defaultBlockState();
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, looks) : state;
    }

    static BlockState shutter(House house, Frame town) {
        return Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, house.front(town));
    }

    static void stand(Sketch sketch, Frame town, House house) {
        Frame frame = house.frame(town);
        shell(sketch, frame, house);
        roof(sketch, frame, house);
        outside(sketch, frame, house);
    }

    static void furnish(Sketch sketch, Frame town, House house) {
        Frame frame = house.frame(town);
        switch (house.use()) {
            case BAKERY -> bakery(sketch, frame, house);
            case HOME -> rooms(sketch, frame, house, 0);
            case INN -> inn(sketch, frame, house);
        }
    }

    private static void shell(Sketch sketch, Frame frame, House house) {
        Look look = look(house);
        int wide = house.wide();
        int deep = house.deep();
        for (int right = -wide; right <= wide; right++) {
            for (int out = -deep; out <= deep + 1; out++) {
                for (int up = out > deep ? House.STOREY : -FOOTING; up <= house.tall(); up++) {
                    boolean low = up < House.STOREY;
                    int edge = low ? deep : deep + 1;
                    boolean wall = Math.abs(right) == wide || out == -deep || out == edge;
                    boolean corner = Math.abs(right) == wide && (out == -deep || out == edge);
                    boolean beam = up % House.STOREY == 0 && up > 0;
                    boolean pane = up % House.STOREY == 2 && (Math.abs(right) == wide ? Math.floorMod(out, 3) == 0 : Math.abs(right) == house.pane());
                    BlockPos at = frame.at(right, up, out);
                    if (up < 1) {
                        sketch.set(at, up == 0 && !wall ? house.kind() % 2 == 0 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS : look.base());
                    } else if (!wall) {
                        sketch.set(at, beam ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                    } else if (corner) {
                        sketch.set(at, low ? look.base() == Blocks.COBBLESTONE ? Blocks.STONE_BRICKS : look.base() : look.post());
                    } else if (beam) {
                        sketch.set(at, beam(look.post(), Math.abs(right) == wide ? frame.front().getAxis() : frame.right().getAxis()));
                    } else if (pane) {
                        sketch.set(at, Blocks.GLASS_PANE);
                    } else if (!low && out == edge && right == 0) {
                        sketch.set(at, look.post());
                    } else {
                        sketch.set(at, up == 1 ? look.base() : up % (House.STOREY * 2) < House.STOREY ? look.wall() : look.second());
                    }
                }
            }
        }
    }

    private static void roof(Sketch sketch, Frame frame, House house) {
        Look look = look(house);
        boolean across = house.kind() / 5 % 3 == 0;
        int wide = house.wide();
        int deep = house.deep();
        int front = deep + 1;
        int half = across ? (front + deep + 1) / 2 : wide;
        int middle = across ? (front - deep) / 2 : 0;
        int length = across ? wide : front;
        int tall = house.tall();
        for (int along = across ? -wide - 1 : -deep - 1; along <= length + 1; along++) {
            boolean gable = across ? Math.abs(along) == wide : along == -deep || along == front;
            boolean inside = across ? Math.abs(along) < wide : along > -deep && along < front;
            for (int aside = -half - 1; aside <= half + 1; aside++) {
                int up = tall + 1 + half - Math.abs(aside);
                BlockPos at = across ? frame.at(along, up, middle + aside) : frame.at(aside, up, along);
                Direction uphill = across ? aside > 0 ? frame.back() : frame.front() : aside > 0 ? frame.left() : frame.right();
                if (aside == 0) {
                    sketch.set(at, look.ridge());
                    sketch.set(at.above(), look.slab());
                } else {
                    sketch.set(at, Sketch.stairs(look.stairs(), uphill));
                }
                for (int y = tall + 1; y < up && Math.abs(aside) <= half; y++) {
                    BlockPos in = at.atY(frame.origin().getY() + y);
                    if (gable) {
                        sketch.set(in, aside == 0 && y == tall + 2 ? Blocks.GLASS_PANE : aside % 2 == 0 ? look.wall() : look.post());
                    } else if (inside) {
                        sketch.set(in, y == tall + 1 ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                    }
                }
            }
        }
        int flank = house.kind() % 2 == 0 ? wide - 1 : 1 - wide;
        for (int up = tall + 1; up <= tall + half + 3; up++) {
            sketch.set(frame.at(flank, up, 1 - deep), Blocks.BRICKS);
        }
        sketch.set(frame.at(flank, tall + half + 4, 1 - deep), house.kind() % 3 == 0 || house.use() != Use.HOME ? Blocks.CAMPFIRE : Blocks.FLOWER_POT);
    }

    private static void outside(Sketch sketch, Frame frame, House house) {
        int wide = house.wide();
        int deep = house.deep();
        int kind = house.kind();
        sketch.door(frame.at(0, 1, deep), frame.front(), look(house).door());
        sketch.set(frame.at(0, 0, deep), look(house).base());
        sketch.set(frame.at(1, 3, deep + 1), lantern());
        if (house.use() == Use.BAKERY || kind % 4 == 3) {
            for (int right = 1 - wide; right < wide; right++) {
                sketch.set(frame.at(right, 3, deep + 2), (Math.floorMod(right, 2) == 0 ? Blocks.WHITE_WOOL : AWNINGS[kind % AWNINGS.length]));
            }
        } else if (kind % 4 == 1) {
            sketch.set(frame.at(wide - 1, 1, deep + 1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            sketch.set(frame.at(wide - 1, 2, deep + 1), FLOWERS[kind % FLOWERS.length]);
        } else if (kind % 4 == 2) {
            for (int flank : new int[] {-1, 1}) {
                sketch.set(frame.at(flank * house.pane(), House.STOREY + 1, deep + 2), look(house).slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
        }
    }

    private static void ladder(Sketch sketch, Frame frame, House house) {
        for (int up = 1; up <= (house.storeys() - 1) * House.STOREY; up++) {
            sketch.set(frame.at(1 - house.wide(), up, 1 - house.deep()), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, frame.front()));
        }
        for (int up = 1; up <= 2; up++) {
            sketch.set(frame.at(1 - house.wide(), (house.storeys() - 1) * House.STOREY + up, 1 - house.deep()), Blocks.AIR);
        }
    }

    private static void lights(Sketch sketch, Frame frame, House house) {
        for (int storey = 1; storey <= house.storeys(); storey++) {
            sketch.set(frame.at(0, storey * House.STOREY - 1, 0), lantern());
        }
        sketch.set(frame.at(0, house.tall() + 1, 0), Blocks.SPRUCE_PLANKS);
    }

    private static void rooms(Sketch sketch, Frame frame, House house, int from) {
        int wide = house.wide();
        int deep = house.deep();
        int kind = house.kind();
        ladder(sketch, frame, house);
        lights(sketch, frame, house);
        if (from == 0) {
            sketch.set(frame.at(0, 1, 0), RUGS[kind % RUGS.length]);
            sketch.set(frame.at(wide - 1, 1, 1 - deep), turned(Blocks.FURNACE, frame.front()));
            sketch.set(frame.at(wide - 2, 1, 1 - deep), turned(TOOLS[kind % TOOLS.length], frame.front()));
            sketch.set(frame.at(1 - wide, 1, deep - 1), Blocks.OAK_FENCE);
            sketch.set(frame.at(1 - wide, 2, deep - 1), RUGS[(kind + 2) % RUGS.length]);
            sketch.set(frame.at(1 - wide, 1, deep - 2), Sketch.stairs(Blocks.SPRUCE_STAIRS, frame.back()));
            sketch.set(frame.at(wide - 1, 1, deep - 1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        }
        for (int storey = Math.max(1, from); storey < house.storeys(); storey++) {
            int floor = storey * House.STOREY;
            sketch.bed(frame.at(wide - 1, floor + 1, 2 - deep), frame.back(), BEDS[(kind + storey) % BEDS.length]);
            sketch.set(frame.at(wide - 2, floor + 1, 1 - deep), turned(TOOLS[(kind / 3 + storey) % TOOLS.length], frame.front()));
            sketch.set(frame.at(0, floor + 1, 1), RUGS[(kind + storey * 3) % RUGS.length]);
            sketch.set(frame.at(wide - 1, floor + 1, deep), turned(Blocks.CHISELED_BOOKSHELF, frame.left()));
        }
    }

    private static void bakery(Sketch sketch, Frame frame, House house) {
        int wide = house.wide();
        int deep = house.deep();
        rooms(sketch, frame, house, 1);
        for (int right = 0; right < wide; right++) {
            sketch.set(frame.at(right, 1, 1 - deep), turned(right % 2 == 0 ? Blocks.SMOKER : Blocks.FURNACE, frame.front()));
            sketch.set(frame.at(right, 2, 1 - deep), right % 2 == 0 ? Blocks.BRICKS : Blocks.BRICK_SLAB);
        }
        for (int right = -1; right < wide; right++) {
            sketch.set(frame.at(right, 1, 1), right == 1 ? Blocks.AIR.defaultBlockState() : Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        sketch.set(frame.at(-1, 2, 1), Blocks.CAKE);
        sketch.set(frame.at(1 - wide, 1, 0), beam(Blocks.HAY_BLOCK, Direction.Axis.Y));
        sketch.set(frame.at(1 - wide, 1, 1), Blocks.COMPOSTER);
        sketch.set(frame.at(1 - wide, 1, deep - 1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        sketch.set(frame.at(1 - wide, 2, deep - 1), Blocks.FLOWER_POT);
    }

    private static void inn(Sketch sketch, Frame frame, House house) {
        int wide = house.wide();
        int deep = house.deep();
        ladder(sketch, frame, house);
        lights(sketch, frame, house);
        for (int right = 1; right < wide; right++) {
            sketch.set(frame.at(right, 1, -1), right == 1 ? Blocks.SPRUCE_TRAPDOOR.defaultBlockState() : Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            sketch.set(frame.at(right, 1, 1 - deep), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, frame.front()));
            sketch.set(frame.at(right, 2, 1 - deep), right % 2 == 0 ? Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, frame.front()) : Blocks.DECORATED_POT.defaultBlockState());
        }
        for (int[] table : new int[][] {{-3, 1}, {3, 2}, {-2, deep - 1}}) {
            sketch.set(frame.at(table[0], 1, table[1]), Blocks.OAK_FENCE);
            sketch.set(frame.at(table[0], 2, table[1]), Blocks.BROWN_CARPET);
            sketch.set(frame.at(table[0] - 1, 1, table[1]), Sketch.stairs(Blocks.OAK_STAIRS, frame.left()));
            sketch.set(frame.at(table[0] + 1, 1, table[1]), Sketch.stairs(Blocks.OAK_STAIRS, frame.right()));
        }
        for (int storey = 1; storey < house.storeys(); storey++) {
            int floor = storey * House.STOREY;
            for (int right : new int[] {-1, 1, 3}) {
                sketch.bed(frame.at(right, floor + 1, 2 - deep), frame.back(), BEDS[(right + storey * 3 + 1) % BEDS.length]);
                sketch.set(frame.at(right + 1, floor + 1, 1 - deep), right == 3 ? Blocks.CHEST.defaultBlockState() : Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            }
            sketch.set(frame.at(0, floor + 1, 1), RUGS[storey]);
            sketch.set(frame.at(-3, floor + 1, deep), turned(Blocks.CHISELED_BOOKSHELF, frame.back()));
        }
    }

    static BlockState top(Block slab) {
        return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    static BlockState under(Block stairs, Direction up) {
        return Sketch.stairs(stairs, up).setValue(BlockStateProperties.HALF, Half.TOP);
    }
}
