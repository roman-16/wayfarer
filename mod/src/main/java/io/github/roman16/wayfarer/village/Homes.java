package io.github.roman16.wayfarer.village;

import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Homes {
    static final int CHIMNEYS = 8;
    private static final int STOREY = 4;

    private Homes() {}

    enum Look {
        BIRCH(Blocks.COBBLESTONE, Blocks.BIRCH_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.BRICK_STAIRS, Blocks.BRICKS, Blocks.BRICK_SLAB, Blocks.OAK_DOOR, Blocks.MUD_BRICKS, Blocks.MUD_BRICK_WALL),
        MUD(Blocks.STONE_BRICKS, Blocks.PACKED_MUD, Blocks.MANGROVE_LOG, Blocks.MANGROVE_STAIRS, Blocks.MANGROVE_PLANKS, Blocks.MANGROVE_SLAB, Blocks.MANGROVE_DOOR, Blocks.BRICKS, Blocks.BRICK_WALL),
        OAK(Blocks.COBBLESTONE, Blocks.OAK_PLANKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_DOOR, Blocks.BRICKS, Blocks.BRICK_WALL),
        PLASTER(Blocks.STONE_BRICKS, Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_DOOR, Blocks.BRICKS, Blocks.BRICK_WALL),
        SPRUCE(Blocks.COBBLESTONE, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_STAIRS, Blocks.OAK_PLANKS, Blocks.OAK_SLAB, Blocks.OAK_DOOR, Blocks.GRANITE, Blocks.GRANITE_WALL),
        STONE(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB, Blocks.SPRUCE_DOOR, Blocks.COBBLESTONE, Blocks.COBBLESTONE_WALL);

        private final Block base;
        private final Block wall;
        private final Block post;
        private final Block tiles;
        private final Block ridge;
        private final Block slab;
        private final Block door;
        private final Block chimney;
        private final Block pot;

        Look(Block base, Block wall, Block post, Block tiles, Block ridge, Block slab, Block door, Block chimney, Block pot) {
            this.base = base;
            this.wall = wall;
            this.post = post;
            this.tiles = tiles;
            this.ridge = ridge;
            this.slab = slab;
            this.door = door;
            this.chimney = chimney;
            this.pot = pot;
        }
    }

    enum Trade {
        BAKER(Blocks.SMOKER, Blocks.YELLOW_BED),
        CARPENTER(Blocks.CRAFTING_TABLE, Blocks.BROWN_BED),
        FARMER(Blocks.COMPOSTER, Blocks.GREEN_BED),
        FLETCHER(Blocks.FLETCHING_TABLE, Blocks.LIGHT_GRAY_BED),
        MASON(Blocks.STONECUTTER, Blocks.GRAY_BED),
        MAYOR(Blocks.CARTOGRAPHY_TABLE, Blocks.RED_BED),
        SCRIBE(Blocks.LECTERN, Blocks.BLUE_BED),
        SHEPHERD(Blocks.LOOM, Blocks.WHITE_BED);

        private final Block tool;
        private final Block bed;

        Trade(Block tool, Block bed) {
            this.tool = tool;
            this.bed = bed;
        }
    }

    record Home(int right, int out, Side side, int wide, int deep, int storeys, boolean across, Look look, Trade trade) {
        Frame frame(Frame village) {
            return new Frame(village.at(right, 0, out), side.of(village));
        }

        private int tall() {
            return storeys * STOREY - 1;
        }

        int ridge() {
            return tall() + 2 + (across ? deep : wide);
        }

        BlockPos step(Frame village) {
            return frame(village).at(0, 1, deep + 1);
        }

        BlockPos bed(Frame village) {
            return frame(village).at(1 - wide, storeys > 1 ? STOREY + 1 : 1, 1 - deep);
        }

        int reach() {
            return Math.max(wide, deep) + 2;
        }

        List<BlockPos> chimneys(Frame village) {
            Frame frame = frame(village);
            List<BlockPos> chimneys = new ArrayList<>();
            for (int flank : new int[] {-1, 1}) {
                chimneys.add(frame.at(flank * (wide - 1), 0, -deep - 1));
                for (int out : new int[] {1 - deep, 0, deep - 1}) {
                    chimneys.add(frame.at(flank * (wide + 1), 0, out));
                }
            }
            return chimneys;
        }

        int top(BlockPos chimney) {
            return ridge() + 1 + Works.mix(chimney, 3);
        }
    }

    enum Side {
        BACK,
        FRONT,
        LEFT,
        RIGHT;

        Direction of(Frame village) {
            return switch (this) {
                case BACK -> village.back();
                case FRONT -> village.front();
                case LEFT -> village.left();
                case RIGHT -> village.right();
            };
        }
    }

    static void build(Sketch sketch, Frame village, Home home) {
        Frame frame = home.frame(village);
        shell(sketch, frame, home);
        roof(sketch, frame, home);
        front(sketch, frame, home);
        inside(sketch, frame, home);
        chimneys(sketch, village, home);
    }

    private static BlockState beam(Block log, Direction.Axis axis) {
        return log.defaultBlockState().hasProperty(RotatedPillarBlock.AXIS) ? log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis) : log.defaultBlockState();
    }

    private static boolean window(Home home, int right, int out) {
        boolean front = out == home.deep() && Math.abs(right) == home.wide() - 1;
        boolean flank = Math.abs(right) == home.wide() && Math.abs(out) == 1;
        boolean back = out == -home.deep() && right == 0;
        return front || flank || back;
    }

    private static void shell(Sketch sketch, Frame frame, Home home) {
        Look look = home.look();
        for (int right = -home.wide(); right <= home.wide(); right++) {
            for (int out = -home.deep(); out <= home.deep(); out++) {
                boolean wall = Math.abs(right) == home.wide() || Math.abs(out) == home.deep();
                boolean corner = Math.abs(right) == home.wide() && Math.abs(out) == home.deep();
                for (int down = 0; down <= 4; down++) {
                    sketch.set(frame.at(right, -down, out), wall || down > 0 ? look.base : look == Look.SPRUCE ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS);
                }
                int gable = home.across() ? Math.abs(right) == home.wide() ? home.deep() - Math.abs(out) : 0 : Math.abs(out) == home.deep() ? home.wide() - Math.abs(right) : 0;
                for (int up = 1; up <= home.ridge() + 1; up++) {
                    BlockPos at = frame.at(right, up, out);
                    boolean floor = home.storeys() > 1 && up == STOREY;
                    if (!wall) {
                        sketch.set(at, floor ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                    } else if (up > home.tall() + gable) {
                        sketch.set(at, Blocks.AIR);
                    } else if (corner) {
                        sketch.set(at, look.post);
                    } else if (floor || up == home.tall() && gable > 0) {
                        sketch.set(at, beam(look.post, Math.abs(right) == home.wide() ? frame.front().getAxis() : frame.right().getAxis()));
                    } else if (up % STOREY == 2 && window(home, right, out)) {
                        sketch.set(at, Blocks.GLASS_PANE);
                    } else {
                        sketch.set(at, up == 1 ? look.base : look.wall);
                    }
                }
            }
        }
    }

    private static void roof(Sketch sketch, Frame frame, Home home) {
        Look look = home.look();
        int span = home.across() ? home.deep() : home.wide();
        int length = (home.across() ? home.wide() : home.deep()) + 1;
        for (int along = -length; along <= length; along++) {
            for (int aside = -span - 1; aside <= span + 1; aside++) {
                int up = home.tall() + 1 + span - Math.abs(aside);
                BlockPos at = home.across() ? frame.at(along, up, aside) : frame.at(aside, up, along);
                Direction uphill = home.across() ? aside > 0 ? frame.back() : frame.front() : aside > 0 ? frame.left() : frame.right();
                if (aside == 0) {
                    sketch.set(at, look.ridge);
                    sketch.set(at.above(), look.slab);
                } else {
                    sketch.set(at, Sketch.stairs(look.tiles, uphill));
                    if (Math.abs(aside) <= span && Math.abs(along) < length) {
                        sketch.set(at.below(), Sketch.stairs(look.tiles, uphill.getOpposite()).setValue(BlockStateProperties.HALF, Half.TOP));
                    }
                }
            }
        }
    }

    private static void front(Sketch sketch, Frame frame, Home home) {
        Look look = home.look();
        int deep = home.deep();
        sketch.door(frame.at(0, 1, deep), frame.front(), look.door);
        sketch.set(frame.at(0, 0, deep + 1), Blocks.STONE_BRICKS);
        for (int flank : new int[] {-1, 1}) {
            sketch.set(frame.at(flank, 2, deep + 1), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, frame.front()));
            for (int right = 2; right <= home.wide(); right++) {
                BlockPos bed = frame.at(flank * right, 1, deep + 1);
                sketch.set(bed.below(), Blocks.GRASS_BLOCK);
                sketch.set(bed, switch (Works.mix(bed, 7)) {
                    case 0 -> Blocks.FLOWERING_AZALEA;
                    case 1 -> Blocks.AZALEA;
                    case 2 -> Blocks.RED_TULIP;
                    case 3 -> Blocks.OXEYE_DAISY;
                    case 4 -> Blocks.CORNFLOWER;
                    case 5 -> Blocks.FERN;
                    default -> Blocks.SWEET_BERRY_BUSH;
                });
            }
        }
    }

    private static void inside(Sketch sketch, Frame frame, Home home) {
        int wide = home.wide();
        int deep = home.deep();
        int up = home.storeys() > 1 ? STOREY + 1 : 1;
        sketch.bed(frame.at(1 - wide, up, 2 - deep), frame.back(), home.trade().bed);
        sketch.set(frame.at(2 - wide, up, 1 - deep), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, frame.front()));
        sketch.set(frame.at(wide - 1, 0, 1 - deep), Blocks.BRICKS);
        sketch.set(frame.at(wide - 1, 1, 1 - deep), Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, frame.front()));
        sketch.set(frame.at(wide - 1, 1, deep - 1), home.trade().tool == Blocks.STONECUTTER || home.trade().tool == Blocks.SMOKER || home.trade().tool == Blocks.LOOM || home.trade().tool == Blocks.LECTERN ? home.trade().tool.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, frame.left()) : home.trade().tool.defaultBlockState());
        sketch.set(frame.at(1 - wide, 1, deep - 1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        BlockPos table = frame.at(home.trade() == Trade.MAYOR ? 0 : wide - 2, 1, 0);
        sketch.set(table, Blocks.SPRUCE_FENCE);
        sketch.set(table.above(), Blocks.BROWN_CARPET);
        sketch.set(table.relative(frame.right()), Sketch.stairs(Blocks.OAK_STAIRS, frame.right()));
        sketch.set(table.relative(frame.left()), Sketch.stairs(Blocks.OAK_STAIRS, frame.left()));
        if (home.storeys() > 1) {
            sketch.set(frame.at(0, STOREY - 1, 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            for (int rung = 1; rung <= STOREY; rung++) {
                sketch.set(frame.at(1 - wide, rung, 0), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, frame.right()));
            }
            sketch.set(frame.at(wide - 1, STOREY + 1, 1 - deep), Blocks.BOOKSHELF);
            sketch.set(frame.at(wide - 1, STOREY + 2, 1 - deep), Blocks.LANTERN);
            sketch.set(frame.at(0, STOREY + 1, 0), home.trade() == Trade.MAYOR ? Blocks.RED_CARPET : Blocks.WHITE_CARPET);
        } else {
            int span = home.across() ? deep : wide;
            sketch.set(frame.at(0, home.tall() + span, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            sketch.set(frame.at(0, 1, 1 - deep), home.trade() == Trade.SHEPHERD ? Blocks.LIGHT_BLUE_CARPET : Blocks.GREEN_CARPET);
        }
    }

    private static void chimneys(Sketch sketch, Frame village, Home home) {
        List<BlockPos> chimneys = home.chimneys(village);
        for (BlockPos foot : chimneys) {
            chimney(sketch, home, foot, foot.equals(chimneys.get(Homes.CHIMNEYS / 2)));
        }
    }

    private static void chimney(Sketch sketch, Home home, BlockPos foot, boolean smokes) {
        int top = home.top(foot);
        for (int up = -2; up <= top; up++) {
            sketch.set(foot.above(up), home.look().chimney);
        }
        sketch.set(foot.above(top + 1), smokes ? Blocks.CAMPFIRE : home.look().pot);
    }

    static void burn(Sketch sketch, Frame village, Home home) {
        Frame frame = home.frame(village);
        for (int right = -home.wide() - 1; right <= home.wide() + 1; right++) {
            for (int out = -home.deep() - 1; out <= home.deep() + 1; out++) {
                boolean within = Math.abs(right) <= home.wide() && Math.abs(out) <= home.deep();
                boolean wall = within && (Math.abs(right) == home.wide() || Math.abs(out) == home.deep());
                boolean corner = Math.abs(right) == home.wide() && Math.abs(out) == home.deep();
                BlockPos floor = frame.at(right, 0, out);
                boolean door = out == home.deep() && right == 0;
                int stands = door || !wall ? 0 : corner ? 2 + Works.mix(floor, 3) : Works.mix(floor, 3);
                sketch.set(floor, wall ? home.look().base : charred(floor));
                for (int up = 1; up <= home.ridge() + 1; up++) {
                    sketch.set(floor.above(up), up > stands ? Blocks.AIR : corner ? Blocks.STRIPPED_DARK_OAK_LOG : up == 1 ? home.look().base : Blocks.COAL_BLOCK);
                }
                if (within && !wall && Works.mix(floor.above(), 5) == 0) {
                    sketch.set(floor.above(), Works.mix(floor, 2) == 0 ? beam(Blocks.STRIPPED_DARK_OAK_LOG, frame.right().getAxis()) : Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                }
            }
        }
        sketch.set(frame.at(0, 1, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, home.storeys() > 1));
        sketch.set(frame.at(1 - home.wide(), 1, 1), Blocks.CAMPFIRE);
        sketch.set(frame.at(home.wide() - 1, 1, 1 - home.deep()), Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, frame.front()));
        for (BlockPos foot : home.chimneys(village)) {
            chimney(sketch, home, foot, false);
        }
    }

    private static double soot(BlockPos at) {
        return Math.sin(at.getX() * 0.55) * Math.cos(at.getZ() * 0.48 + 1) + Math.sin((at.getX() + at.getZ()) * 0.27) * 0.7 + Works.mix(at, 10) * 0.04;
    }

    static boolean singed(BlockPos at) {
        return soot(at) > -0.55;
    }

    static Block charred(BlockPos at) {
        double soot = soot(at);
        return soot > 0.75 ? Blocks.BLACK_CONCRETE_POWDER : soot > 0.45 ? Blocks.GRAY_CONCRETE_POWDER : Works.mix(at, 8) == 0 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT;
    }
}
