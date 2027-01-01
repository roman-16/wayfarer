package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Timber {
    private static final int FOOTING = 4;
    private static final int STOREY = 4;

    private static final Look[] LOOKS = {
            new Look(Blocks.OAK_PLANKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_PLANKS, Blocks.OAK_DOOR),
            new Look(Blocks.BIRCH_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.OAK_PLANKS, Blocks.SPRUCE_DOOR),
            new Look(Blocks.STRIPPED_OAK_WOOD, Blocks.STRIPPED_BIRCH_LOG, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.HAY_BLOCK, Blocks.OAK_DOOR),
            new Look(Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.BIRCH_STAIRS, Blocks.BIRCH_SLAB, Blocks.BIRCH_PLANKS, Blocks.BIRCH_DOOR),
            new Look(Blocks.STRIPPED_BIRCH_WOOD, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_DOOR)};
    private static final Block[] BEDS = {Blocks.RED_BED, Blocks.WHITE_BED, Blocks.LIGHT_GRAY_BED, Blocks.BROWN_BED, Blocks.GREEN_BED, Blocks.BLUE_BED, Blocks.PURPLE_BED};
    private static final Block[] RUGS = {Blocks.RED_CARPET, Blocks.LIGHT_BLUE_CARPET, Blocks.YELLOW_CARPET, Blocks.BROWN_CARPET, Blocks.MAGENTA_CARPET, Blocks.GREEN_CARPET};
    private static final Block[] TOOLS = {Blocks.NOTE_BLOCK, Blocks.LOOM, Blocks.SMOKER, Blocks.CRAFTING_TABLE, Blocks.CARTOGRAPHY_TABLE, Blocks.BOOKSHELF, Blocks.FLETCHING_TABLE, Blocks.STONECUTTER, Blocks.COMPOSTER, Blocks.SMITHING_TABLE, Blocks.CAULDRON};

    private Timber() {}

    private record Look(Block wall, Block post, Block tiles, Block slab, Block ridge, Block door) {
        boolean thatch() {
            return ridge == Blocks.HAY_BLOCK;
        }
    }

    private static Look look(Lot lot) {
        return LOOKS[lot.kind() % LOOKS.length];
    }

    private static boolean unfinished(Lot lot) {
        return lot.kind() % 7 == 4;
    }

    static void build(Sketch sketch, Frame town, Lot lot) {
        Frame frame = lot.frame(town);
        shell(sketch, frame, lot);
        roof(sketch, frame, lot);
        Ruins.chimney(sketch, frame, lot, lot.ridge() + 2 + lot.kind() % 3);
        if (lot.kind() % 3 == 0) {
            sketch.set(frame.at(lot.flank() * (lot.wide() + 1), lot.ridge() + 3, 0), Blocks.CAMPFIRE);
            sketch.set(frame.at(lot.flank() * (lot.wide() + 1), lot.ridge() + 4, 0), Blocks.AIR);
            sketch.set(frame.at(lot.flank() * (lot.wide() + 1), lot.ridge() + 5, 0), Blocks.AIR);
        }
        front(sketch, frame, lot);
        beside(sketch, frame, lot);
        inside(sketch, frame, lot);
    }

    private static boolean window(Lot lot, int right, int out) {
        boolean front = out == lot.deep() && Math.abs(right) == lot.wide() - 1;
        boolean flank = Math.abs(right) == lot.wide() && right * lot.flank() < 0 && Math.abs(out) == 1;
        boolean back = out == -lot.deep() && Math.abs(right) == 1;
        return front || flank || back;
    }

    private static void shell(Sketch sketch, Frame frame, Lot lot) {
        Look look = look(lot);
        int wide = lot.wide();
        int deep = lot.deep();
        for (int right = -wide; right <= wide; right++) {
            for (int out = -deep; out <= deep; out++) {
                boolean wall = Math.abs(right) == wide || Math.abs(out) == deep;
                boolean corner = Math.abs(right) == wide && Math.abs(out) == deep;
                for (int down = 0; down <= FOOTING; down++) {
                    BlockPos at = frame.at(right, -down, out);
                    sketch.set(at, wall || down > 0 ? Soot.stone(at, 1) : lot.kind() % 2 == 0 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS);
                }
                int rises = unfinished(lot) ? 0 : lot.across() ? Math.abs(right) == wide ? deep - Math.abs(out) : 0 : Math.abs(out) == deep ? wide - Math.abs(right) : 0;
                for (int up = 1; up <= lot.ridge() + 1; up++) {
                    BlockPos at = frame.at(right, up, out);
                    boolean floor = lot.storeys() > 1 && up == STOREY;
                    if (!wall) {
                        sketch.set(at, floor ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                    } else if (up > lot.tall() + rises) {
                        sketch.set(at, Blocks.AIR);
                    } else if (corner) {
                        sketch.set(at, look.post());
                    } else if (floor || up == lot.tall() && rises > 0) {
                        sketch.set(at, Soot.beam(look.post(), Math.abs(right) == wide ? frame.front().getAxis() : frame.right().getAxis()));
                    } else if (up % STOREY == 2 && window(lot, right, out)) {
                        sketch.set(at, Blocks.GLASS_PANE);
                    } else {
                        sketch.set(at, up == 1 ? Soot.stone(at, 1) : look.wall());
                    }
                }
            }
        }
    }

    private static void roof(Sketch sketch, Frame frame, Lot lot) {
        Look look = look(lot);
        int span = lot.span();
        int length = (lot.across() ? lot.wide() : lot.deep()) + 1;
        for (int along = -length; along <= length; along++) {
            for (int aside = -span - 1; aside <= span + 1; aside++) {
                int up = lot.tall() + 1 + span - Math.abs(aside);
                BlockPos at = lot.across() ? frame.at(along, up, aside) : frame.at(aside, up, along);
                Direction uphill = lot.across() ? aside > 0 ? frame.back() : frame.front() : aside > 0 ? frame.left() : frame.right();
                Direction.Axis axis = lot.across() ? frame.right().getAxis() : frame.front().getAxis();
                if (unfinished(lot)) {
                    bare(sketch, look, at, along, aside, span, uphill, axis);
                } else if (aside == 0) {
                    sketch.set(at, look.ridge());
                    sketch.set(at.above(), look.slab());
                } else if (look.thatch()) {
                    sketch.set(at, Math.abs(aside) > span ? look.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP) : Soot.beam(Blocks.HAY_BLOCK, axis));
                } else {
                    sketch.set(at, Sketch.stairs(look.tiles(), uphill));
                    if (Math.abs(aside) <= span && Math.abs(along) < length) {
                        sketch.set(at.below(), Soot.under(look.tiles(), uphill.getOpposite()));
                    }
                }
            }
        }
    }

    private static void bare(Sketch sketch, Look look, BlockPos at, int along, int aside, int span, Direction uphill, Direction.Axis axis) {
        if (aside == 0) {
            sketch.set(at, Soot.beam(look.post(), axis));
        } else if (along < 0 && Math.abs(aside) <= span) {
            sketch.set(at, Sketch.stairs(look.tiles(), uphill));
        } else if (Math.floorMod(along, 2) == 0 && Math.abs(aside) <= span) {
            sketch.set(at, aside > 0 ? Blocks.LIGHT_GRAY_WOOL.defaultBlockState() : Sketch.stairs(look.tiles(), uphill));
        } else if (aside > 0 && aside <= span) {
            sketch.set(at, aside % 2 == 0 ? Blocks.WHITE_WOOL : Blocks.LIGHT_GRAY_WOOL);
        }
    }

    private static void front(Sketch sketch, Frame frame, Lot lot) {
        Look look = look(lot);
        int deep = lot.deep();
        int wide = lot.wide();
        sketch.door(frame.at(0, 1, deep), frame.front(), look.door());
        sketch.set(frame.at(0, 0, deep + 1), Blocks.COBBLESTONE);
        if (lot.kind() % 5 == 0) {
            for (int right = -wide; right <= wide; right++) {
                for (int out = deep + 1; out <= deep + 2; out++) {
                    sketch.set(frame.at(right, 0, out), Blocks.SPRUCE_PLANKS);
                    sketch.set(frame.at(right, 3, out), look.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                }
            }
            for (int post : new int[] {-wide, wide}) {
                sketch.set(frame.at(post, 1, deep + 2), Blocks.SPRUCE_FENCE);
                sketch.set(frame.at(post, 2, deep + 2), Blocks.SPRUCE_FENCE);
            }
            sketch.set(frame.at(wide - 1, 1, deep + 1), Sketch.stairs(Blocks.SPRUCE_STAIRS, frame.back()));
            sketch.set(frame.at(1, 2, deep + 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            return;
        }
        sketch.set(frame.at(1, 3, deep + 1), look.slab());
        sketch.set(frame.at(1, 2, deep + 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int right = 2; right <= wide; right++) {
            for (int flank : new int[] {-1, 1}) {
                BlockPos bed = frame.at(flank * right, 1, deep + 1);
                sketch.set(bed.below(), Blocks.GRASS_BLOCK);
                sketch.set(bed, (right + lot.kind()) % 3 == 0 ? Blocks.SWEET_BERRY_BUSH : lot.kind() % 4 == 1 ? Blocks.OXEYE_DAISY : Things.FIREWEED.get());
            }
        }
    }

    private static void beside(Sketch sketch, Frame frame, Lot lot) {
        int right = -lot.flank() * (lot.wide() + 1);
        int next = -lot.flank() * (lot.wide() + 2);
        switch (lot.kind() % 4) {
            case 0 -> {
                for (int out = -2; out <= 2; out++) {
                    sketch.set(frame.at(next, 1, out), Blocks.OAK_FENCE);
                    sketch.set(frame.at(right, 0, out), out == 0 ? Blocks.COMPOSTER : Blocks.FARMLAND);
                    sketch.set(frame.at(right, 1, out), out == 0 ? Blocks.AIR.defaultBlockState() : (out < 0 ? Blocks.CARROTS : Blocks.POTATOES).defaultBlockState().setValue(BlockStateProperties.AGE_7, 4 + Math.abs(out)));
                }
            }
            case 1 -> {
                for (int out = -2; out <= 1; out++) {
                    sketch.set(frame.at(right, 1, out), Soot.beam(out % 2 == 0 ? Blocks.OAK_LOG : Blocks.STRIPPED_OAK_LOG, frame.right().getAxis()));
                }
                sketch.set(frame.at(right, 2, -1), Soot.beam(Blocks.BIRCH_LOG, frame.right().getAxis()));
                sketch.set(frame.at(right, 2, 0), Soot.beam(Blocks.OAK_LOG, frame.right().getAxis()));
            }
            case 2 -> {
                for (int out = -lot.deep(); out <= 0; out++) {
                    for (int aside : new int[] {right, next}) {
                        sketch.set(frame.at(aside, 0, out), Blocks.COARSE_DIRT);
                        sketch.set(frame.at(aside, 3, out), look(lot).slab());
                    }
                }
                for (int out : new int[] {-lot.deep(), 0}) {
                    sketch.set(frame.at(next, 1, out), Blocks.OAK_FENCE);
                    sketch.set(frame.at(next, 2, out), Blocks.OAK_FENCE);
                }
                sketch.set(frame.at(right, 1, -lot.deep() + 1), Blocks.HAY_BLOCK);
                sketch.set(frame.at(right, 1, -1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            }
            default -> {
                for (int out : new int[] {-1, 1}) {
                    for (int up = 1; up <= lot.tall() + 1; up++) {
                        sketch.set(frame.at(right, up, out), Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0));
                    }
                }
                sketch.set(frame.at(right, 1, 0), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
            }
        }
    }

    private static BlockState turned(Block block, Direction way) {
        BlockState state = block.defaultBlockState();
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(BlockStateProperties.HORIZONTAL_FACING, way) : state;
    }

    private static void inside(Sketch sketch, Frame frame, Lot lot) {
        int wide = lot.wide();
        int deep = lot.deep();
        int side = lot.flank();
        int up = lot.storeys() > 1 ? STOREY + 1 : 1;
        sketch.bed(frame.at(-side * (wide - 1), up, 2 - deep), frame.back(), BEDS[lot.kind() % BEDS.length]);
        sketch.set(frame.at(-side * (wide - 2), up, 1 - deep), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, frame.front()));
        Direction inward = side > 0 ? frame.left() : frame.right();
        sketch.set(frame.at(side * (wide - 1), 1, 0), turned(Blocks.FURNACE, inward));
        sketch.set(frame.at(side * (wide - 1), 1, 1 - deep), turned(TOOLS[lot.kind() % TOOLS.length], inward));
        sketch.set(frame.at(side * (wide - 1), 1, deep - 1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        BlockPos table = frame.at(-side, 1, lot.storeys() > 1 ? 1 : deep - 2);
        sketch.set(table, lot.kind() % 3 == 0 ? Blocks.OAK_FENCE : lot.kind() % 3 == 1 ? Blocks.SPRUCE_FENCE : Blocks.BARREL);
        if (lot.kind() % 3 != 2) {
            sketch.set(table.above(), RUGS[(lot.kind() + 2) % RUGS.length]);
        }
        sketch.set(frame.at(0, up, -1), RUGS[lot.kind() % RUGS.length]);
        if (lot.storeys() > 1) {
            sketch.set(frame.at(side, STOREY - 1, -1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            for (int rung = 1; rung <= STOREY; rung++) {
                sketch.set(frame.at(-side * (wide - 1), rung, 0), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, side > 0 ? frame.right() : frame.left()));
            }
            sketch.set(frame.at(side * (wide - 1), STOREY + 1, 1 - deep), Blocks.BOOKSHELF);
            sketch.set(frame.at(side * (wide - 1), STOREY + 2, 1 - deep), Blocks.LANTERN);
        } else {
            BlockPos hook = frame.at(0, lot.tall() + 1, 0);
            sketch.set(hook, Soot.beam(look(lot).post(), frame.right().getAxis()));
            for (int right = 1 - wide; right < wide; right++) {
                sketch.set(frame.at(right, lot.tall() + 1, 0), Soot.beam(look(lot).post(), frame.right().getAxis()));
            }
            sketch.set(hook.below(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
    }
}
