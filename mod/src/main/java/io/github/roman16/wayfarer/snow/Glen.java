package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.town.TableSettingBlock;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class Glen {
    static final int REACH = 62;
    private static final int EDGE = 40;
    private static final int FADES = 18;
    private static final int GARDEN = 7;
    private static final int LEAVES = 26;
    private static final int LONG = 7;
    private static final int LOFT = 3;
    private static final int SHORT = 5;
    private static final double SQUARE = 10.8;
    private static final double THAWS_TO = 0.5;
    private static final double TREAD = 1.7;

    private final boolean green;
    private final ServerLevel level;
    private final BlockPos middle;
    private final Sketch sketch = new Sketch();
    private final Tarn tarn;

    private Glen(ServerLevel level, Tarn tarn, boolean green) {
        this.green = green;
        this.level = level;
        this.middle = tarn.glen();
        this.tarn = tarn;
    }

    enum House {
        SEEKERS(20, 22, LONG, Items.LEATHER_BOOTS),
        GARDENERS(78, 24, SHORT, Items.IRON_SHOVEL),
        EMBROIDERERS(132, 23, LONG, Items.WHITE_WOOL),
        SOUPS(186, 25, SHORT, Items.CARROT),
        WOODCUTTERS(238, 23, SHORT, Items.STICK),
        EMPTY(292, 26, SHORT, Items.COBWEB);

        private final double degrees;
        private final int half;
        private final double out;
        private final Item thing;

        House(double degrees, double out, int half, Item thing) {
            this.degrees = degrees;
            this.half = half;
            this.out = out;
            this.thing = thing;
        }

        private double angle(Tarn tarn) {
            return Math.atan2(tarn.lake().getZ() - tarn.glen().getZ(), tarn.lake().getX() - tarn.glen().getX()) + Math.toRadians(degrees);
        }

        Frame frame(Tarn tarn) {
            BlockPos at = tarn.glen().offset((int) Math.round(Math.cos(angle(tarn)) * out), 0, (int) Math.round(Math.sin(angle(tarn)) * out));
            return new Frame(at, Direction.getNearest(tarn.glen().getX() - at.getX(), 0, tarn.glen().getZ() - at.getZ()));
        }

        BlockPos bed(Tarn tarn, int which) {
            return frame(tarn).at(which % 2 == 0 ? -2 : 2, 1, -half + 1 + which / 2 * 3);
        }

        BlockPos step(Tarn tarn) {
            return frame(tarn).at(0, 1, half + 2);
        }

        BlockPos table(Tarn tarn) {
            return frame(tarn).at(0, 1, half - 3);
        }
    }

    static BlockPos pedestal(Tarn tarn) {
        return tarn.glen().above(3);
    }

    static BlockPos hearth(Tarn tarn) {
        double angle = Math.atan2(tarn.lake().getZ() - tarn.glen().getZ(), tarn.lake().getX() - tarn.glen().getX()) - Math.toRadians(14);
        return tarn.glen().offset((int) Math.round(Math.cos(angle) * 15), 1, (int) Math.round(Math.sin(angle) * 15));
    }

    static Vec3 hearthPoints(Tarn tarn) {
        BlockPos fire = hearth(tarn);
        return new Vec3(tarn.lake().getX() - fire.getX(), 0, tarn.lake().getZ() - fire.getZ()).normalize();
    }

    static Sketch plan(ServerLevel level, Tarn tarn) {
        Glen glen = new Glen(level, tarn, false);
        glen.ground();
        glen.garden();
        for (House house : House.values()) {
            glen.house(house);
        }
        glen.hearth();
        glen.yards();
        return glen.sketch;
    }

    private static double share(int dx, int dz) {
        return Mth.smoothstep(Math.clamp((Math.hypot(dx, dz) + noise(dx, dz, 9) * 2 - EDGE) / FADES, 0, 1));
    }

    private static double noise(double x, double z, double size) {
        return Math.sin(x / size) * Math.cos(z / size * 1.3 + 1) + Math.sin((x + z) / size * 0.7 + 2) * 0.6;
    }

    private void ground() {
        for (int dx = -EDGE - FADES; dx <= EDGE + FADES; dx++) {
            for (int dz = -EDGE - FADES; dz <= EDGE + FADES; dz++) {
                double share = share(dx, dz);
                if (share >= 1) {
                    continue;
                }
                BlockPos column = middle.offset(dx, 0, dz);
                BlockPos was = Land.ground(level, column.getX(), column.getZ());
                int height = (int) Math.round(Mth.lerp(share, middle.getY(), was.getY()));
                for (int y = Math.max(was.getY(), height) + LEAVES; y > height; y--) {
                    if (!level.isEmptyBlock(column.atY(y))) {
                        sketch.set(column.atY(y), Blocks.AIR);
                    }
                }
                for (int y = was.getY(); y < height; y++) {
                    sketch.set(column.atY(y), Blocks.DIRT);
                }
                boolean trodden = trodden(dx, dz);
                sketch.set(column.atY(height), trodden ? path(column).defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyDirtBlock.SNOWY, true));
                if (!trodden) {
                    cover(column.atY(height), dx, dz, share);
                }
            }
        }
    }

    private Block path(BlockPos at) {
        return switch (Works.mix(at, 6)) {
            case 0, 1 -> Blocks.GRAVEL;
            case 2 -> green ? Blocks.MOSSY_COBBLESTONE : Blocks.PACKED_ICE;
            case 3 -> Blocks.COARSE_DIRT;
            default -> green ? Blocks.DIRT_PATH : Blocks.COARSE_DIRT;
        };
    }

    private void cover(BlockPos ground, int dx, int dz, double share) {
        if (green) {
            grown(ground.above());
            return;
        }
        double deep = (1.6 + noise(dx, dz, 7) * 0.6) * (1 - share) + share * 0.4;
        int whole = (int) deep;
        for (int up = 1; up <= whole; up++) {
            sketch.set(ground.above(up), Blocks.SNOW_BLOCK);
        }
        sketch.set(ground.above(whole + 1), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.max(1, (int) ((deep - whole) * 8))));
    }

    private void grown(BlockPos at) {
        Block[] flowers = {Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.DANDELION, Blocks.PINK_TULIP, Blocks.ALLIUM};
        int kind = Works.mix(at, 11);
        if (kind < 4) {
            sketch.set(at, Blocks.SHORT_GRASS);
        } else if (kind < 7) {
            sketch.set(at, flowers[Works.mix(new BlockPos(at.getX() / 3, 0, at.getZ() / 3), flowers.length)]);
        }
    }

    private boolean trodden(int dx, int dz) {
        double away = Math.hypot(dx, dz);
        if (away > GARDEN + 0.5 && away < SQUARE) {
            return true;
        }
        BlockPos fire = hearth(tarn);
        if (Math.hypot(middle.getX() + dx - fire.getX(), middle.getZ() + dz - fire.getZ()) < 4.2) {
            return true;
        }
        for (House house : House.values()) {
            BlockPos step = house.step(tarn);
            if (along(dx, dz, Math.atan2(step.getZ() - middle.getZ(), step.getX() - middle.getX()), Math.hypot(step.getX() - middle.getX(), step.getZ() - middle.getZ()) + 0.5, 0.5)) {
                return true;
            }
        }
        return along(dx, dz, Math.atan2(tarn.lake().getZ() - middle.getZ(), tarn.lake().getX() - middle.getX()), EDGE + FADES, 1.8);
    }

    private static boolean along(int dx, int dz, double angle, double length, double bends) {
        double far = dx * Math.cos(angle) + dz * Math.sin(angle);
        return far > GARDEN && far < length && Math.abs(-dx * Math.sin(angle) + dz * Math.cos(angle) + Math.sin(far * 0.3) * bends * Math.min(1, (length - far) / 6)) < TREAD;
    }

    private void put(int dx, int up, int dz, Block block) {
        sketch.set(middle.offset(dx, up, dz), block);
    }

    private void garden() {
        for (int dx = -GARDEN; dx <= GARDEN; dx++) {
            for (int dz = -GARDEN; dz <= GARDEN; dz++) {
                double away = Math.hypot(dx, dz);
                if (away > GARDEN + 0.4) {
                    continue;
                }
                for (int up = 1; up <= 5; up++) {
                    put(dx, up, dz, Blocks.AIR);
                }
                BlockPos at = middle.offset(dx, 0, dz);
                boolean lane = Math.abs(dx) < 1 || Math.abs(dz) < 1;
                if (away > GARDEN - 0.6 && !lane) {
                    put(dx, 1, dz, Works.mix(at, 3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
                    if (!green) {
                        sketch.set(at.above(2), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + Works.mix(at.above(), 3)));
                    }
                } else if (lane || away < 2.5) {
                    put(dx, 0, dz, Works.mix(at, 2) == 0 ? Blocks.GRAVEL : Blocks.COBBLESTONE);
                } else {
                    bed(at);
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                put(dx, 0, dz, Blocks.POLISHED_ANDESITE);
                if (Math.abs(dx) + Math.abs(dz) == 1) {
                    sketch.set(middle.offset(dx, 1, dz), Sketch.stairs(Blocks.POLISHED_ANDESITE_STAIRS, Direction.getNearest(-dx, 0, -dz)));
                }
            }
        }
        put(0, 1, 0, Blocks.STONE_BRICKS);
        put(0, 2, 0, Blocks.CHISELED_STONE_BRICKS);
        for (int[] tree : new int[][] {{4, 4}, {-4, -4}, {4, -4}, {-4, 4}}) {
            tree(tree[0], tree[1]);
        }
    }

    private void bed(BlockPos at) {
        int kind = Works.mix(at, 6);
        sketch.set(at, green ? Blocks.GRASS_BLOCK : Blocks.PODZOL);
        if (green) {
            if (kind == 0) {
                sketch.set(at.above(), Blocks.SWEET_BERRY_BUSH);
            } else {
                grown(at.above());
            }
        } else if (kind < 2) {
            sketch.set(at.above(), Blocks.DEAD_BUSH);
        }
    }

    private void tree(int dx, int dz) {
        for (int up = 1; up <= 5; up++) {
            put(dx, up, dz, Blocks.CHERRY_LOG);
        }
        put(dx, 0, dz, Blocks.DIRT);
        for (Direction arm : Direction.Plane.HORIZONTAL) {
            sketch.set(middle.offset(dx, 4, dz).relative(arm), Blocks.CHERRY_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, arm.getAxis()));
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int up = 4; up <= 6; up++) {
                    BlockPos at = middle.offset(dx + x, up, dz + z);
                    if (Math.hypot(Math.hypot(x, z), (up - 5) * 1.4) >= 2.5 || sketch.planned(at).is(Blocks.CHERRY_LOG)) {
                        continue;
                    }
                    if (green) {
                        sketch.set(at, Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                    } else if (Works.mix(at, 5) == 0) {
                        sketch.set(at, Blocks.CHERRY_FENCE);
                    }
                }
            }
        }
    }

    private void set(Frame frame, int right, int up, int out, Block block) {
        sketch.set(frame.at(right, up, out), block);
    }

    private void set(Frame frame, int right, int up, int out, BlockState state) {
        sketch.set(frame.at(right, up, out), state);
    }

    private static BlockState hanging() {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    private void house(House house) {
        Frame frame = house.frame(tarn);
        int half = house.half;
        walls(frame, half);
        roof(frame, half);
        set(frame, 0, 5, half, house == House.EMPTY ? Blocks.SPRUCE_PLANKS : Blocks.ORANGE_STAINED_GLASS);
        sketch.door(frame.at(0, 1, half), frame.front(), Blocks.SPRUCE_DOOR);
        for (int side : new int[] {-2, 2}) {
            set(frame, side, 2, half, Blocks.GLASS_PANE);
        }
        for (int up = 1; up <= 10; up++) {
            set(frame, 0, up, -half, up > 9 ? Blocks.COBBLESTONE_WALL : Works.mix(frame.at(0, up, -half), 4) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
        }
        if (house == House.EMPTY) {
            forsaken(frame, half);
            return;
        }
        set(frame, 0, 11, -half, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
        for (int side : new int[] {-2, 2}) {
            set(frame, side, 1, half + 2, Blocks.SPRUCE_FENCE);
            set(frame, side, 2, half + 2, Blocks.SPRUCE_FENCE);
            set(frame, side, 3, half + 2, Blocks.LANTERN);
            set(frame, side, 0, half + 2, Blocks.COARSE_DIRT);
        }
        inside(house, frame, half);
    }

    private void walls(Frame frame, int half) {
        for (int out = -half; out <= half; out++) {
            for (int right = -LOFT; right <= LOFT; right++) {
                boolean wall = Math.abs(right) == LOFT || Math.abs(out) == half;
                boolean corner = Math.abs(right) == LOFT && Math.abs(out) == half;
                BlockPos at = frame.at(right, 0, out);
                for (int down = 0; down <= 3; down++) {
                    sketch.set(at.below(down), wall || down > 0 ? Blocks.COBBLESTONE : Blocks.SPRUCE_PLANKS);
                }
                int gable = Math.abs(out) == half ? 7 - Math.abs(right) : 3;
                for (int up = 1; up <= 7; up++) {
                    BlockPos here = at.above(up);
                    boolean beam = Math.abs(out) == half && up == 4 && Math.abs(right) < LOFT;
                    sketch.set(here, !wall || up > gable ? Blocks.AIR : corner ? Blocks.STRIPPED_SPRUCE_LOG : up == 1 ? Works.mix(here, 3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE : beam ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS);
                }
            }
        }
        for (int out = -half + 3; out < half; out += 4) {
            for (int side : new int[] {-1, 1}) {
                set(frame, side * LOFT, 2, out, Blocks.STRIPPED_SPRUCE_LOG);
                set(frame, side * LOFT, 3, out, Blocks.STRIPPED_SPRUCE_LOG);
            }
            for (int right = -2; right <= 2; right++) {
                set(frame, right, 4, out, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()));
            }
        }
    }

    private void roof(Frame frame, int half) {
        for (int out = -half - 1; out <= half + 1; out++) {
            boolean edge = Math.abs(out) == half + 1;
            sod(frame.at(0, 8, out), edge);
            if (!edge) {
                set(frame, 0, 7, out, Blocks.SPRUCE_PLANKS);
            }
            for (int side : new int[] {-1, 1}) {
                Direction down = side > 0 ? frame.right() : frame.left();
                for (int right = 1; right <= 5; right++) {
                    BlockPos at = frame.at(right * side, 8 - right, out);
                    if (edge) {
                        sketch.set(at, Sketch.stairs(Blocks.DARK_OAK_STAIRS, down.getOpposite()));
                        sketch.set(at.below(), Sketch.stairs(Blocks.DARK_OAK_STAIRS, down).setValue(StairBlock.HALF, Half.TOP));
                    } else {
                        sod(at, false);
                        if (right < 4) {
                            sketch.set(at.below(), Sketch.stairs(Blocks.SPRUCE_STAIRS, down).setValue(StairBlock.HALF, Half.TOP));
                        }
                    }
                }
            }
            if (edge) {
                set(frame, 0, 9, out, Blocks.DARK_OAK_FENCE);
                for (int side : new int[] {-1, 1}) {
                    set(frame, side, 9, out, Blocks.DARK_OAK_FENCE);
                    set(frame, side, 10, out, Blocks.DARK_OAK_FENCE);
                }
            }
        }
    }

    private void sod(BlockPos at, boolean edge) {
        if (edge) {
            sketch.set(at, Blocks.DARK_OAK_LOG);
        } else if (green) {
            sketch.set(at, Works.mix(at, 5) == 0 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
            grown(at.above());
        } else if (Works.mix(at, 7) == 0) {
            sketch.set(at, Blocks.MOSS_BLOCK);
        } else {
            sketch.set(at, Blocks.SNOW_BLOCK);
            sketch.set(at.above(), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + Works.mix(at, 4)));
        }
    }

    private void forsaken(Frame frame, int half) {
        set(frame, -2, 1, -half + 1, Blocks.COBWEB);
        set(frame, 2, 3, half - 1, Blocks.COBWEB);
        set(frame, 1, 1, 0, Sketch.stairs(Blocks.SPRUCE_STAIRS, frame.right()));
        set(frame, 0, 1, 0, Blocks.SPRUCE_FENCE);
        set(frame, 0, 2, 0, Blocks.SPRUCE_PRESSURE_PLATE);
        sketch.bed(frame.at(2, 1, -half + 2), frame.back(), Blocks.LIGHT_GRAY_BED);
        for (int right = -2; right <= 2; right++) {
            for (int out = 1; out < half; out++) {
                BlockPos at = frame.at(right, 1, out);
                if (Works.mix(at, 3) != 0 && right != 0 && !green) {
                    sketch.set(at, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + Works.mix(at, 3)));
                }
            }
        }
    }

    private void inside(House house, Frame frame, int half) {
        Block bed = switch (house) {
            case WOODCUTTERS -> Blocks.RED_BED;
            case EMBROIDERERS -> Blocks.WHITE_BED;
            case GARDENERS -> Blocks.GREEN_BED;
            case SEEKERS -> Blocks.BLUE_BED;
            default -> Blocks.YELLOW_BED;
        };
        for (int which = 0; which < beds(house); which++) {
            BlockPos head = house.bed(tarn, which);
            sketch.bed(head.relative(frame.front()), frame.back(), bed);
        }
        set(frame, 0, 0, -half + 1, Blocks.STONE_BRICKS);
        set(frame, 0, 1, -half + 1, Blocks.CAMPFIRE);
        BlockPos table = house.table(tarn);
        sketch.set(table, Blocks.SPRUCE_FENCE);
        sketch.set(table.above(), Blocks.SPRUCE_PRESSURE_PLATE);
        sketch.set(table.relative(frame.right()), Sketch.stairs(Blocks.SPRUCE_STAIRS, frame.right()));
        sketch.set(table.relative(frame.left()), Sketch.stairs(Blocks.SPRUCE_STAIRS, frame.left()));
        for (int out = -half + 3; out < half; out += 4) {
            set(frame, 0, 3, out, hanging());
        }
        for (int out = -1; out <= 1; out++) {
            set(frame, 0, 1, out - half / 2 + 2, house == House.EMBROIDERERS ? Blocks.RED_CARPET : house == House.GARDENERS ? Blocks.GREEN_CARPET : Blocks.WHITE_CARPET);
        }
        switch (house) {
            case WOODCUTTERS -> {
                set(frame, 2, 1, half - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                set(frame, -2, 1, half - 1, Blocks.CRAFTING_TABLE);
                set(frame, -2, 1, half - 2, Blocks.SPRUCE_LOG);
            }
            case EMBROIDERERS -> {
                set(frame, -2, 1, half - 1, Blocks.LOOM);
                set(frame, 2, 1, half - 1, Blocks.WHITE_WOOL);
                set(frame, 2, 2, half - 1, Blocks.RED_WOOL);
                set(frame, 2, 1, half - 2, Blocks.YELLOW_WOOL);
                set(frame, -2, 1, 0, Blocks.BARREL);
            }
            case GARDENERS -> {
                set(frame, 2, 1, half - 1, Blocks.COMPOSTER);
                set(frame, -2, 1, half - 1, Blocks.FLOWER_POT);
                set(frame, -2, 1, half - 2, Blocks.FLOWER_POT);
                set(frame, 2, 1, 0, green ? Blocks.POTTED_POPPY : Blocks.POTTED_DEAD_BUSH);
            }
            case SEEKERS -> {
                set(frame, -2, 1, half - 1, Blocks.CARTOGRAPHY_TABLE);
                set(frame, 2, 1, half - 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, frame.back()));
                set(frame, 2, 1, 0, Blocks.BARREL);
            }
            default -> {
                set(frame, 2, 1, half - 1, Blocks.SMOKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, frame.back()));
                set(frame, 2, 1, half - 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
                set(frame, -2, 1, half - 1, Blocks.BARREL);
                set(frame, -2, 2, half - 1, Blocks.BARREL);
            }
        }
    }

    private static int beds(House house) {
        return switch (house) {
            case EMBROIDERERS -> 3;
            default -> 1;
        };
    }

    private void hearth() {
        BlockPos fire = hearth(tarn);
        for (BlockPos at : BlockPos.betweenClosed(fire.offset(-3, 0, -3), fire.offset(3, 2, 3))) {
            sketch.set(at, Blocks.AIR);
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                sketch.set(fire.offset(dx, -1, dz), path(fire.offset(dx, -1, dz)));
            }
        }
        sketch.set(fire, Blocks.CAMPFIRE);
        Lake.stones(sketch, fire, hearthPoints(tarn));
        Vec3 back = hearthPoints(tarn).scale(-3);
        BlockPos log = BlockPos.containing(Vec3.atCenterOf(fire).add(back));
        sketch.set(log, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.getNearest(back.x, 0, back.z).getClockWise().getAxis()));
    }

    static BlockPos bowl(Tarn tarn) {
        Vec3 side = hearthPoints(tarn).yRot((float) Math.PI / 2).scale(3);
        return BlockPos.containing(Vec3.atCenterOf(hearth(tarn)).add(side));
    }

    private void yards() {
        Frame wood = House.WOODCUTTERS.frame(tarn);
        for (int out = -3; out <= 0; out++) {
            for (int up = 1; up <= 3 - (out + 3) / 2; up++) {
                set(wood, 7, up, out, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, wood.right().getAxis()));
            }
        }
        Frame line = House.EMBROIDERERS.frame(tarn);
        for (int out : new int[] {-3, 3}) {
            for (int up = 1; up <= 4; up++) {
                set(line, 7, up, out, Blocks.SPRUCE_FENCE);
            }
        }
        for (int out = -2; out <= 2; out++) {
            set(line, 7, 4, out, Blocks.SPRUCE_FENCE);
            if (out % 2 == 0) {
                Block cloth = out == 0 ? Blocks.WHITE_WALL_BANNER : out < 0 ? Blocks.RED_WALL_BANNER : Blocks.YELLOW_WALL_BANNER;
                set(line, 8, 4, out, cloth.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, line.right()));
            }
        }
        Frame snowman = House.EMBROIDERERS.frame(tarn);
        set(snowman, -7, 1, 5, green ? head(snowman) : Blocks.SNOW_BLOCK.defaultBlockState());
        set(snowman, -7, 2, 5, green ? Blocks.AIR.defaultBlockState() : Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, SnowLayerBlock.MAX_HEIGHT));
        set(snowman, -7, 3, 5, green ? Blocks.AIR.defaultBlockState() : head(snowman));
    }

    private static BlockState head(Frame frame) {
        return Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front());
    }

    static void furnish(ServerLevel level, Tarn tarn) {
        for (House house : House.values()) {
            Frame frame = house.frame(tarn);
            BlockPos.betweenClosedStream(frame.at(-3, 1, -house.half), frame.at(3, 3, house.half)).forEach(at -> {
                if (level.getBlockEntity(at) instanceof BaseContainerBlockEntity box && box.isEmpty() && box.getContainerSize() >= 27) {
                    box.setItem(11, new ItemStack(house.thing, 1 + Works.mix(at, 2)));
                    box.setItem(14, new ItemStack(Items.BREAD, 2 + Works.mix(at, 3)));
                }
            });
        }
        BlockPos bowl = bowl(tarn);
        level.setBlockAndUpdate(bowl, Things.TABLE_SETTING.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(TableSettingBlock.FOOD, TableSettingBlock.Food.STEW));
    }

    private boolean roofed(BlockPos at) {
        return Arrays.stream(House.values()).anyMatch(house -> {
            Frame frame = house.frame(tarn);
            BlockPos off = at.subtract(frame.origin());
            int out = off.getX() * frame.front().getStepX() + off.getZ() * frame.front().getStepZ();
            int right = off.getX() * frame.right().getStepX() + off.getZ() * frame.right().getStepZ();
            return Math.abs(right) <= 5 && Math.abs(out) <= house.half + 2;
        });
    }

    private static boolean mantles(BlockState state) {
        return state.isAir() || state.is(BlockTags.SNOW) || state.is(BlockTags.FLOWERS) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN);
    }

    private void mantle() {
        for (int dx = -EDGE - FADES; dx <= EDGE + FADES; dx++) {
            for (int dz = -EDGE - FADES; dz <= EDGE + FADES; dz++) {
                double share = share(dx, dz);
                BlockPos column = middle.offset(dx, 0, dz);
                if (share >= THAWS_TO || Math.hypot(dx, dz) < GARDEN + 0.5 || trodden(dx, dz)) {
                    continue;
                }
                if (roofed(column)) {
                    eaves(column, dx, dz);
                    continue;
                }
                BlockPos top = column.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()));
                while (top.getY() > middle.getY() - FADES && mantles(level.getBlockState(top))) {
                    if (!level.getBlockState(top).isAir()) {
                        sketch.set(top, Blocks.AIR);
                    }
                    top = top.below();
                }
                if (level.getBlockState(top).is(Blocks.GRASS_BLOCK)) {
                    sketch.set(top, Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyDirtBlock.SNOWY, !green));
                    cover(top, dx, dz, share);
                } else if (green) {
                    sheltered(top);
                }
            }
        }
    }

    private void sheltered(BlockPos roof) {
        for (BlockPos at = roof; at.getY() > middle.getY() - FADES && !level.getBlockState(at).is(Blocks.GRASS_BLOCK); at = at.below()) {
            if (level.getBlockState(at).is(BlockTags.SNOW)) {
                sketch.set(at, Blocks.AIR);
                if (level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                    sketch.set(at.below(), Blocks.GRASS_BLOCK);
                }
            }
        }
    }

    private void eaves(BlockPos ground, int dx, int dz) {
        if (!level.getBlockState(ground).is(Blocks.GRASS_BLOCK)) {
            return;
        }
        for (int up = 1; up <= LOFT && mantles(level.getBlockState(ground.above(up))); up++) {
            sketch.set(ground.above(up), Blocks.AIR);
        }
        sketch.set(ground, Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyDirtBlock.SNOWY, !green));
        cover(ground, dx, dz, 0);
    }

    private void paths() {
        for (int dx = -EDGE; dx <= EDGE; dx++) {
            for (int dz = -EDGE; dz <= EDGE; dz++) {
                if (share(dx, dz) == 0 && trodden(dx, dz)) {
                    sketch.set(middle.offset(dx, 0, dz), path(middle.offset(dx, 0, dz)));
                }
            }
        }
    }

    private static Sketch furnished(ServerLevel level, Tarn tarn, boolean green) {
        Glen glen = new Glen(level, tarn, green);
        glen.paths();
        glen.garden();
        for (House house : House.values()) {
            glen.house(house);
        }
        glen.yards();
        return glen.sketch;
    }

    static List<Map.Entry<BlockPos, BlockState>> turn(ServerLevel level, Tarn tarn, boolean green) {
        Map<BlockPos, BlockState> before = furnished(level, tarn, !green).blocks();
        Map<BlockPos, BlockState> after = new HashMap<>();
        Map<BlockPos, BlockState> next = furnished(level, tarn, green).blocks();
        next.forEach((at, state) -> {
            BlockState now = level.getBlockState(at);
            BlockState was = before.getOrDefault(at, Blocks.AIR.defaultBlockState());
            if (!state.is(was.getBlock()) && (now.is(was.getBlock()) || mantles(now))) {
                after.put(at, state);
            }
        });
        before.keySet().stream().filter(at -> !next.containsKey(at) && mantles(level.getBlockState(at)) && !level.isEmptyBlock(at)).forEach(at -> after.put(at, Blocks.AIR.defaultBlockState()));
        Glen mantle = new Glen(level, tarn, green);
        mantle.mantle();
        mantle.sketch.blocks().forEach((at, state) -> {
            BlockState now = level.getBlockState(at);
            if (now != state && (mantles(now) || now.is(Blocks.GRASS_BLOCK))) {
                after.put(at, state);
            }
        });
        return after.entrySet().stream().sorted(Comparator.comparingDouble((Map.Entry<BlockPos, BlockState> change) -> away(tarn, change.getKey())).thenComparingInt(change -> change.getKey().getY())).toList();
    }

    static double away(Tarn tarn, BlockPos at) {
        return Math.hypot(at.getX() - tarn.glen().getX(), at.getZ() - tarn.glen().getZ());
    }
}
