package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Cottages {
    private static final int FOOTING = 5;
    private static final int TALL = 3;

    private static final Look[] LOOKS = {
            new Look(Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR),
            new Look(Blocks.CALCITE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR),
            new Look(Blocks.MUD_BRICKS, Blocks.STRIPPED_MANGROVE_LOG, Blocks.MANGROVE_STAIRS, Blocks.MANGROVE_SLAB, Blocks.MANGROVE_PLANKS, Blocks.MANGROVE_DOOR, Blocks.MANGROVE_TRAPDOOR),
            new Look(Blocks.SMOOTH_SANDSTONE, Blocks.STRIPPED_OAK_LOG, Blocks.BRICK_STAIRS, Blocks.BRICK_SLAB, Blocks.BRICKS, Blocks.OAK_DOOR, Blocks.OAK_TRAPDOOR)};
    private static final Block[] BEDS = {Blocks.BLUE_BED, Blocks.GREEN_BED, Blocks.YELLOW_BED, Blocks.RED_BED, Blocks.WHITE_BED, Blocks.ORANGE_BED};
    private static final Block[] FLOWERS = {Blocks.RED_TULIP, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.PINK_TULIP, Blocks.ORANGE_TULIP, Blocks.AZURE_BLUET};
    private static final Block[] TREES = {Blocks.OAK_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.BIRCH_LEAVES};
    private static final Block[] TOOLS = {Blocks.LOOM, Blocks.SMOKER, Blocks.BOOKSHELF, Blocks.CRAFTING_TABLE, Blocks.COMPOSTER, Blocks.CARTOGRAPHY_TABLE, Blocks.FLETCHING_TABLE};

    private Cottages() {}

    record Cottage(Frame frame, int number, int wide, int deep) {
        BlockPos door() {
            return frame.at(0, 1, deep);
        }

        BlockPos step() {
            return frame.at(0, 1, deep + 1);
        }

        BlockPos bed() {
            return frame.at(1 - wide, 1, 1 - deep);
        }

        BlockPos lectern() {
            return frame.at(1, 1, 1 - deep);
        }

        BlockPos chest() {
            return frame.at(2 - wide, 1, 1 - deep);
        }

        private Look look() {
            return LOOKS[number * 3 % LOOKS.length];
        }
    }

    private record Look(Block wall, Block post, Block tiles, Block slab, Block ridge, Block door, Block shutter) {}

    static void ground(ServerLevel level, Cottage cottage) {
        Frame frame = cottage.frame();
        int reach = Math.max(cottage.wide(), cottage.deep()) + 4;
        for (int right = -reach; right <= reach; right++) {
            for (int out = -reach; out <= reach; out++) {
                BlockPos column = frame.at(right, 0, out);
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                int beyond = Math.max(0, Math.max(Math.abs(right) - cottage.wide() - 2, Math.abs(out) - cottage.deep() - 2));
                int target = Math.clamp(ground.getY(), frame.origin().getY() - beyond, frame.origin().getY() + beyond);
                for (int y = Math.max(ground.getY(), target) + 3; y > target; y--) {
                    Works.set(level, column.atY(y), Blocks.AIR);
                }
                for (int y = ground.getY(); y < target; y++) {
                    Works.set(level, column.atY(y), Blocks.DIRT);
                }
                Works.set(level, column.atY(target), Blocks.GRASS_BLOCK);
            }
        }
    }

    static void build(ServerLevel level, Cottage cottage) {
        stand(level, cottage);
        number(level, cottage);
    }

    static void stand(ServerLevel level, Cottage cottage) {
        Sketch sketch = new Sketch();
        shell(sketch, cottage);
        roof(sketch, cottage);
        outside(sketch, cottage);
        inside(sketch, cottage);
        sketch.raise(level, Integer.MAX_VALUE);
    }

    private static BlockState beam(Block log, Direction.Axis axis) {
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private static boolean window(Cottage cottage, int right, int out) {
        boolean front = out == cottage.deep() && (Math.abs(right) == 2 || Math.abs(right) == cottage.wide() - 1 && cottage.wide() > 4);
        return front || out == -cottage.deep() && Math.abs(right) == 2 || Math.abs(right) == cottage.wide() && out == 0;
    }

    private static void shell(Sketch sketch, Cottage cottage) {
        Look look = cottage.look();
        int wide = cottage.wide();
        int deep = cottage.deep();
        Frame frame = cottage.frame();
        for (int right = -wide; right <= wide; right++) {
            for (int out = -deep; out <= deep; out++) {
                boolean wall = Math.abs(right) == wide || Math.abs(out) == deep;
                boolean post = Math.abs(out) == deep && (Math.abs(right) == wide || Math.abs(right) == 1 && wide == 4) || Math.abs(right) == wide && Math.abs(out) == deep;
                for (int down = 0; down <= FOOTING; down++) {
                    sketch.set(frame.at(right, -down, out), wall || down > 0 ? Blocks.COBBLESTONE : Blocks.OAK_PLANKS);
                }
                int gable = Math.abs(right) == wide ? deep - Math.abs(out) : 0;
                for (int up = 1; up <= TALL + deep + 3; up++) {
                    BlockPos at = frame.at(right, up, out);
                    if (!wall || up > TALL + gable) {
                        sketch.set(at, Blocks.AIR);
                    } else if (post && up <= TALL) {
                        sketch.set(at, look.post());
                    } else if (up == TALL && gable > 0 || up == TALL && Math.abs(out) == deep) {
                        sketch.set(at, beam(look.post(), Math.abs(right) == wide ? frame.front().getAxis() : frame.right().getAxis()));
                    } else if (up == 2 && window(cottage, right, out)) {
                        sketch.set(at, Blocks.GLASS_PANE);
                    } else {
                        sketch.set(at, up == 1 && cottage.number() % 3 == 0 ? Blocks.COBBLESTONE : look.wall());
                    }
                }
            }
        }
    }

    private static void roof(Sketch sketch, Cottage cottage) {
        Look look = cottage.look();
        Frame frame = cottage.frame();
        for (int right = -cottage.wide() - 1; right <= cottage.wide() + 1; right++) {
            for (int out = -cottage.deep() - 1; out <= cottage.deep() + 1; out++) {
                int up = TALL + 1 + cottage.deep() - Math.abs(out);
                BlockPos at = frame.at(right, up, out);
                Direction uphill = out > 0 ? frame.back() : frame.front();
                if (out == 0) {
                    sketch.set(at, look.ridge());
                    sketch.set(at.above(), look.slab());
                } else {
                    sketch.set(at, Sketch.stairs(look.tiles(), uphill));
                    if (Math.abs(out) <= cottage.deep() && Math.abs(right) <= cottage.wide()) {
                        sketch.set(at.below(), Sketch.stairs(look.tiles(), uphill.getOpposite()).setValue(BlockStateProperties.HALF, Half.TOP));
                    }
                }
            }
        }
        int chimney = cottage.number() % 2 == 0 ? cottage.wide() - 1 : 1 - cottage.wide();
        for (int up = 1; up <= TALL + cottage.deep() + 3; up++) {
            sketch.set(frame.at(chimney, up, 0), Blocks.BRICKS);
        }
        sketch.set(frame.at(chimney, TALL + cottage.deep() + 4, 0), cottage.number() % 3 == 1 ? Blocks.BRICK_WALL : Blocks.CAMPFIRE);
        sketch.set(frame.at(chimney, 1, 1), Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, frame.front()));
    }

    private static void outside(Sketch sketch, Cottage cottage) {
        Look look = cottage.look();
        Frame frame = cottage.frame();
        int deep = cottage.deep();
        int number = cottage.number();
        sketch.door(cottage.door(), frame.front(), look.door());
        sketch.set(frame.at(0, 0, deep + 1), Blocks.STONE_BRICKS);
        for (int right = -cottage.wide(); right <= cottage.wide(); right++) {
            if (window(cottage, right, deep)) {
                BlockPos box = frame.at(right, 1, deep + 1);
                sketch.set(box, Blocks.COMPOSTER.defaultBlockState());
                sketch.set(box, look.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                sketch.set(frame.at(right, 2, deep + 1), look.shutter().defaultBlockState().setValue(TrapDoorBlock.FACING, frame.front()).setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.HALF, Half.BOTTOM));
            } else if (right != 0 && Math.abs(right) != 1) {
                sketch.set(frame.at(right, 0, deep + 1), Blocks.GRASS_BLOCK);
                sketch.set(frame.at(right, 1, deep + 1), FLOWERS[number % FLOWERS.length]);
            }
        }
        sketch.set(frame.at(-1, 3, deep + 1), look.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        sketch.set(frame.at(-1, 2, deep + 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        yard(sketch, cottage);
    }

    private static void yard(Sketch sketch, Cottage cottage) {
        Frame frame = cottage.frame();
        int beside = cottage.wide() + 2;
        int number = cottage.number();
        switch (number % 4) {
            case 0 -> {
                for (int out = -2; out <= 2; out++) {
                    sketch.set(frame.at(beside, 0, out), Blocks.FARMLAND);
                    sketch.set(frame.at(beside, 1, out), (out % 2 == 0 ? Blocks.CARROTS : Blocks.WHEAT).defaultBlockState().setValue(BlockStateProperties.AGE_7, 5 + Math.abs(out) % 3));
                }
            }
            case 1 -> {
                for (int up = 1; up <= 3; up++) {
                    sketch.set(frame.at(beside, up, 1), Blocks.OAK_LOG);
                }
                for (int right = -2; right <= 2; right++) {
                    for (int out = -2; out <= 2; out++) {
                        for (int up = 3; up <= 5; up++) {
                            if (Math.abs(right) + Math.abs(out) + Math.abs(up - 4) < 4 && !(right == 0 && out == 0 && up == 3) && right > -2) {
                                sketch.set(frame.at(beside + right, up, 1 + out), TREES[number % TREES.length].defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                            }
                        }
                    }
                }
            }
            case 2 -> {
                for (int out = -2; out <= 1; out++) {
                    sketch.set(frame.at(beside, 1, out), beam(out % 2 == 0 ? Blocks.OAK_LOG : Blocks.BIRCH_LOG, frame.right().getAxis()));
                }
                sketch.set(frame.at(beside, 2, -1), beam(Blocks.OAK_LOG, frame.right().getAxis()));
            }
            default -> {
                sketch.set(frame.at(beside, 1, -1), Blocks.HAY_BLOCK);
                sketch.set(frame.at(beside, 1, 0), Blocks.HAY_BLOCK);
                sketch.set(frame.at(beside, 2, 0), Blocks.HAY_BLOCK);
                sketch.set(frame.at(beside, 1, 2), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            }
        }
    }

    private static void inside(Sketch sketch, Cottage cottage) {
        Frame frame = cottage.frame();
        int wide = cottage.wide();
        int deep = cottage.deep();
        int number = cottage.number();
        sketch.bed(frame.at(1 - wide, 1, 2 - deep), frame.back(), BEDS[number % BEDS.length]);
        sketch.set(cottage.chest(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, frame.front()));
        Block tool = TOOLS[number % TOOLS.length];
        BlockState stands = tool.defaultBlockState();
        sketch.set(frame.at(wide - 1, 1, 1 - deep), stands.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? stands.setValue(BlockStateProperties.HORIZONTAL_FACING, frame.front()) : stands);
        sketch.set(frame.at(wide - 2, 1, deep - 1), Blocks.OAK_FENCE);
        sketch.set(frame.at(wide - 2, 2, deep - 1), number % 2 == 0 ? Blocks.WHITE_CARPET : Blocks.RED_CARPET);
        sketch.set(frame.at(wide - 1, 1, deep - 1), Sketch.stairs(Blocks.OAK_STAIRS, frame.right()));
        sketch.set(frame.at(0, TALL + deep, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        sketch.set(frame.at(0, 1, 0), number % 3 == 0 ? Blocks.LIGHT_BLUE_CARPET : number % 3 == 1 ? Blocks.YELLOW_CARPET : Blocks.GREEN_CARPET);
    }

    private static void number(ServerLevel level, Cottage cottage) {
        sign(level, cottage.frame().at(1, 2, cottage.deep() + 1), cottage.frame().front(), DyeColor.BLACK, Map.of(1, Component.literal(Integer.toString(cottage.number()))));
    }

    static void sign(ServerLevel level, BlockPos at, Direction front, DyeColor colour, Map<Integer, Component> lines) {
        Works.set(level, at, Blocks.BIRCH_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, front));
        if (level.getBlockEntity(at) instanceof SignBlockEntity board) {
            SignText text = new SignText().setColor(colour);
            for (Map.Entry<Integer, Component> line : lines.entrySet()) {
                text = text.setMessage(line.getKey(), line.getValue());
            }
            board.setText(text, true);
            board.setWaxed(true);
            level.sendBlockUpdated(at, board.getBlockState(), board.getBlockState(), Works.FLAGS);
        }
    }
}
