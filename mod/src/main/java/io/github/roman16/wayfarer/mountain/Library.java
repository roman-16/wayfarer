package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class Library {
    static final int REACH = 40;
    static final int ROOMS = 10;
    private static final int CRAG = 14;
    private static final int DOME = 10;
    private static final int EAST_FROM = 8;
    private static final int EAST_TO = 19;
    private static final int HALL = 9;
    private static final int HIGH = 31;
    private static final int NORTH_TO = -19;
    private static final int SPLIT = 14;
    private static final int UPPER = 5;
    private static final int WING = 4;
    private static final int ROOF = 10;
    private static final double SEEN_BLOCKS = 9;
    private static final double SCOOP = 5.3;
    private static final double SWEEP = 140;
    private static final double[] STAIRS = {5.1, 7.7};

    private final ServerLevel level;
    private final Peak peak;
    private final Frame frame;
    private final Sketch sketch = new Sketch();

    private Library(ServerLevel level, Peak peak) {
        this.level = level;
        this.peak = peak;
        this.frame = peak.frame();
    }

    static Sketch plan(ServerLevel level, Peak peak) {
        Library library = new Library(level, peak);
        library.ground();
        library.tower();
        library.stairs();
        library.dome();
        library.telescope();
        library.wing(true);
        library.wing(false);
        library.hall();
        library.kitchen();
        library.sleeping();
        library.reading();
        library.upstairs();
        library.missing();
        library.set(-2, 1, -4, Blocks.LANTERN);
        library.set(-2, 1, 4, Blocks.LANTERN);
        books(library.frame).values().forEach(at -> library.sketch.set(at, Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, library.frame.front())));
        library.terrace();
        return library.sketch;
    }

    static BlockPos stove(Frame frame) {
        return frame.at(4, 2, -5);
    }

    static Vec3 chair(Frame frame) {
        return Vec3.atBottomCenterOf(frame.at(3, 1, -2));
    }

    static Vec3 otherChair(Frame frame) {
        return Vec3.atBottomCenterOf(frame.at(5, 1, -2));
    }

    static Map<String, BlockPos> books(Frame frame) {
        return Map.of("agreement", frame.at(4, DOME, 6), "digging", frame.at(1, UPPER + 1, -HALL - 2), "king", frame.at(-3, 1, -3), "pieces", frame.at(0, UPPER + 1, 1 - EAST_TO), "soup", frame.at(HALL + 4, 1, -2), "talking", frame.at(HALL + 4, UPPER + 1, -3),
                "towns", frame.at(5, DOME, -3), "wayfarers", frame.at(-3, 1, 3));
    }

    static BlockPos pages(Frame frame) {
        return frame.at(2, 1, NORTH_TO + 1);
    }

    static BlockPos draughty(Frame frame) {
        return frame.at(0, 1, NORTH_TO);
    }

    static BlockPos eyepiece(Frame frame) {
        return frame.at(0, DOME + 1, 1);
    }

    public static Vec3 lens(Peak peak) {
        return Vec3.atCenterOf(peak.frame().at(0, 17, 15));
    }

    public static Optional<BlockPos> edge(ServerLevel level, BlockPos from) {
        return Mountains.of(level.getServer()).library().map(Peak::frame).filter(frame -> from.closerThan(frame.at(0, 1, NORTH_TO - 5), SEEN_BLOCKS)).map(frame -> frame.at(0, 1, NORTH_TO - 1));
    }

    public static boolean quiet(BlockPos at) {
        return Mountains.known().peak().map(Peak::frame).filter(frame -> at.closerThan(frame.at(0, 2, NORTH_TO - 1), SEEN_BLOCKS)).isPresent();
    }

    private void set(int right, int up, int out, Block block) {
        sketch.set(frame.at(right, up, out), block);
    }

    private void set(int right, int up, int out, BlockState state) {
        sketch.set(frame.at(right, up, out), state);
    }

    private int mix(int right, int up, int out, int kinds) {
        return Works.mix(frame.at(right, up, out), kinds);
    }

    private static Block rock(BlockPos at) {
        int kind = Works.mix(new BlockPos(at.getX() / 2, at.getY() / 2, at.getZ() / 2), 10);
        return kind < 5 ? Blocks.STONE : kind < 7 ? Blocks.ANDESITE : kind < 9 ? Blocks.TUFF : Blocks.COBBLESTONE;
    }

    private Block masonry(int right, int up, int out) {
        int kind = mix(right, up, out, 10);
        return kind < 6 ? Blocks.STONE_BRICKS : kind < 8 ? Blocks.TUFF_BRICKS : kind < 9 ? Blocks.CRACKED_STONE_BRICKS : Blocks.ANDESITE;
    }

    private static BlockState hanging() {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    private static boolean covers(int right, int out) {
        return Math.hypot(right, out) < HALL + 3 || out >= -WING - 2 && out <= WING + 2 && right > 0 && right <= EAST_TO + 2 || Math.abs(right) <= WING + 2 && out < 0 && out >= NORTH_TO - 9 || Math.abs(right) <= 6 && out > 0 && out <= Peak.TERRACE;
    }

    private void ground() {
        for (int right = -REACH / 2; right <= REACH / 2 + 4; right++) {
            for (int out = NORTH_TO - 14; out <= Peak.TERRACE + 2; out++) {
                double beyond = beyond(right, out);
                if (beyond > 7) {
                    continue;
                }
                boolean inside = beyond <= 0;
                BlockPos column = frame.at(right, 0, out);
                int slope = inside ? 0 : (int) Math.round(beyond * 1.2);
                for (int up = HIGH; up > slope; up--) {
                    BlockPos at = column.above(up);
                    if (!level.isEmptyBlock(at)) {
                        sketch.set(at, Blocks.AIR);
                    }
                }
                for (int down = inside ? 0 : slope; down < 40; down++) {
                    BlockPos at = column.below(down);
                    boolean open = level.getBlockState(at).getCollisionShape(level, at).isEmpty();
                    if (!open && down > slope + 2) {
                        break;
                    }
                    sketch.set(at, down == slope && !inside && mix(right, -down, out, 5) < 4 ? Blocks.SNOW_BLOCK : rock(at));
                }
            }
        }
    }

    private static double beyond(int right, int out) {
        double least = Double.MAX_VALUE;
        for (int dr = -8; dr <= 8; dr++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (covers(right + dr, out + dz)) {
                    least = Math.min(least, Math.hypot(dr, dz));
                }
            }
        }
        return least;
    }

    private void tower() {
        for (int right = -11; right <= 11; right++) {
            for (int out = -11; out <= 11; out++) {
                double away = Math.hypot(right, out);
                boolean buttress = (Math.abs(right) > 2 || out < 0) && away >= HALL + 0.5 && away < HALL + 1.8 && Math.abs(Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(out, right))), 45) - 22) > 17;
                for (int up = 0; up <= HALL; up++) {
                    if (away < HALL + 0.5 && away >= HALL - 0.6) {
                        set(right, up, out, up == 5 || up == HALL ? Blocks.POLISHED_ANDESITE : masonry(right, up, out));
                    } else if (buttress && up > 0 && up <= 7) {
                        set(right, up, out, up == 7 ? Blocks.STONE_BRICK_SLAB : Blocks.POLISHED_ANDESITE);
                    } else if (away < HALL - 0.5) {
                        boolean floor = up == 0 || up == HALL;
                        boolean shelf = away > HALL - 1.6 && up >= 1 && up <= 6;
                        set(right, up, out, floor ? right % 4 == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS : shelf && mix(right, up, out, 9) != 0 ? Blocks.BOOKSHELF : Blocks.AIR);
                    }
                }
            }
        }
        for (int eighth = 0; eighth < 8; eighth++) {
            double angle = Math.toRadians(eighth * 45 + 22.5);
            for (int up : new int[] {7, 8}) {
                pierce(angle, up);
            }
        }
        for (int up = 1; up <= 3; up++) {
            for (int out = HALL - 2; out <= HALL + 1; out++) {
                for (int right = -1; right <= 1; right++) {
                    boolean gap = right == 0 && up < 3;
                    set(right, up, out, gap || out < HALL - 1 ? Blocks.AIR : out > HALL ? Blocks.AIR : masonry(right, up, out));
                }
            }
        }
        sketch.door(frame.at(0, 1, HALL), frame.front(), Blocks.DARK_OAK_DOOR);
        set(0, 0, HALL, Blocks.POLISHED_ANDESITE);
    }

    private void pierce(double angle, int up) {
        for (double turn = -0.09; turn <= 0.09; turn += 0.03) {
            for (double away = HALL - 1.6; away <= HALL + 0.7; away += 0.25) {
                int right = (int) Math.round(Math.cos(angle + turn) * away);
                int out = (int) Math.round(Math.sin(angle + turn) * away);
                double exact = Math.hypot(right, out);
                if (exact >= HALL - 0.6 && exact < HALL + 0.5) {
                    set(right, up, out, Blocks.YELLOW_STAINED_GLASS_PANE);
                }
            }
        }
    }

    private void stairs() {
        for (int right = -8; right <= 8; right++) {
            for (int out = -8; out <= 8; out++) {
                double away = Math.hypot(right, out);
                double turned = Mth.positiveModulo(Math.toDegrees(Math.atan2(-out, -right)) + 72, 360);
                if (away < STAIRS[0] || away > STAIRS[1] || turned > SWEEP) {
                    continue;
                }
                double height = 0.5 + turned / SWEEP * (HALL + 0.01 - 0.5);
                int full = Mth.floor(height);
                boolean half = height - full >= 0.5;
                for (int up = 1; up <= HALL; up++) {
                    set(right, up, out, up < full ? mix(right, up, out, 6) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.BOOKSHELF : up == full ? Blocks.SPRUCE_PLANKS : up == full + 1 && half ? Blocks.SPRUCE_SLAB : up == HALL && height < 5.6 ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                }
            }
        }
    }

    private void dome() {
        Block[] copper = {Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.WAXED_OXIDIZED_COPPER, Blocks.WAXED_WEATHERED_CUT_COPPER, Blocks.WAXED_OXIDIZED_CUT_COPPER};
        for (int right = -10; right <= 10; right++) {
            for (int out = -10; out <= 10; out++) {
                for (int up = 0; up <= 10; up++) {
                    double away = Math.sqrt(right * right + out * out + up * up * 1.15);
                    boolean slit = Math.abs(right) <= 1 && out > 1;
                    if (away < 9.1) {
                        set(right, DOME + up, out, Blocks.AIR);
                    } else if (away < 10.2) {
                        set(right, DOME + up, out, slit && up > 1 ? Blocks.AIR : right == 0 || out == 0 || Math.abs(right) == 2 && out > 0 ? Blocks.WAXED_EXPOSED_COPPER : copper[mix(right, up, out, copper.length)]);
                    }
                }
            }
        }
        for (int[] at : new int[][] {{6, 2}, {-6, 2}, {3, -7}, {-3, -7}}) {
            set(at[0], DOME, at[1], mix(at[0], 0, at[1], 2) == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
            set(at[0], DOME + 1, at[1], Blocks.CANDLE);
        }
        set(5, DOME, 4, Blocks.CARTOGRAPHY_TABLE);
        set(-5, DOME, 4, Blocks.SPRUCE_FENCE);
        set(-5, DOME + 1, 4, Blocks.SPRUCE_PRESSURE_PLATE);
    }

    private void telescope() {
        for (int along = 2; along <= 13; along++) {
            int up = DOME + 2 + Math.round(along * 0.42f);
            boolean ring = along == 8 || along == 13 || along == 2;
            set(0, up, along, along == 13 ? Blocks.LIGHT_BLUE_STAINED_GLASS : ring ? Blocks.GOLD_BLOCK : Blocks.WAXED_COPPER_BLOCK);
            if (along >= 6) {
                for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    set(side[0], up + side[1], along, ring ? Blocks.GOLD_BLOCK : Blocks.WAXED_CUT_COPPER);
                }
            }
        }
        set(0, DOME, 1, Blocks.POLISHED_DEEPSLATE_WALL);
        set(0, DOME + 1, 1, Things.TELESCOPE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()));
        for (int up = 0; up <= 3; up++) {
            set(0, DOME + up, 4, up == 3 ? Blocks.WAXED_COPPER_GRATE : Blocks.POLISHED_DEEPSLATE);
        }
    }

    private BlockPos wing(boolean east, int along, int up, int across) {
        return east ? frame.at(along, up, across) : frame.at(across, up, -along);
    }

    private void wing(boolean east) {
        Direction away = east ? frame.right() : frame.back();
        Direction side = east ? frame.front() : frame.right();
        for (int along = EAST_FROM; along <= EAST_TO; along++) {
            for (int across = -WING; across <= WING; across++) {
                int peakUp = ROOF + WING + 1 - Math.abs(across);
                for (int up = 0; up <= ROOF + WING + 1; up++) {
                    BlockPos at = wing(east, along, up, across);
                    boolean tower = Math.hypot(at.getX() - peak.base().getX(), at.getZ() - peak.base().getZ()) < (up < HALL ? HALL + 0.5 : HALL + 1.3);
                    if (tower) {
                        continue;
                    }
                    boolean outer = along == EAST_TO || Math.abs(across) == WING;
                    boolean gable = up > ROOF && up < peakUp && along == EAST_TO;
                    if (up == 0 || up == UPPER) {
                        sketch.set(at, outer ? Blocks.POLISHED_ANDESITE : Blocks.SPRUCE_PLANKS);
                    } else if (up == peakUp) {
                        sketch.set(at, across == 0 ? Blocks.DARK_OAK_SLAB.defaultBlockState() : Sketch.stairs(Blocks.DARK_OAK_STAIRS, across < 0 ? side : side.getOpposite()));
                    } else if (up <= ROOF && outer || gable) {
                        sketch.set(at, Works.mix(at, 10) < 6 ? Blocks.STONE_BRICKS : Works.mix(at, 10) < 9 ? Blocks.TUFF_BRICKS : Blocks.CRACKED_STONE_BRICKS);
                    } else {
                        sketch.set(at, up < peakUp && along == SPLIT && up <= ROOF ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.AIR);
                    }
                }
                for (int[] eave : new int[][] {{WING + 1, ROOF}, {-WING - 1, ROOF}}) {
                    sketch.set(wing(east, along, eave[1], eave[0]), Sketch.stairs(Blocks.DARK_OAK_STAIRS, eave[0] < 0 ? side : side.getOpposite()));
                }
            }
        }
        for (int storey : new int[] {1, UPPER + 1}) {
            for (int up = 0; up < 2; up++) {
                sketch.set(wing(east, SPLIT, storey + up, 0), Blocks.AIR);
            }
            for (int along : new int[] {11, 17}) {
                for (int across : new int[] {-WING, WING}) {
                    sketch.set(wing(east, along, storey + 1, across), Blocks.YELLOW_STAINED_GLASS_PANE);
                    sketch.set(wing(east, along, storey + 2, across), Blocks.YELLOW_STAINED_GLASS_PANE);
                }
            }
        }
        for (int along = HALL - 2; along <= HALL + 1; along++) {
            for (int up = 1; up <= 2; up++) {
                sketch.set(wing(east, along, up, 0), Blocks.AIR);
            }
        }
        for (int step = 0; step < UPPER; step++) {
            for (int up = step + 1; up <= UPPER + 3; up++) {
                sketch.set(wing(east, 10 + step - (step == 4 ? 1 : 0), up, WING - 1), Blocks.AIR);
            }
        }
        for (int step = 0; step < 4; step++) {
            sketch.set(wing(east, 10 + step, step + 1, WING - 1), Sketch.stairs(Blocks.SPRUCE_STAIRS, away));
            for (int up = 1; up <= step; up++) {
                sketch.set(wing(east, 10 + step, up, WING - 1), Blocks.BARREL);
            }
        }
        sketch.set(wing(east, SPLIT, UPPER, WING - 1), Blocks.SPRUCE_PLANKS);
        sketch.set(wing(east, SPLIT - 1, UPPER, WING - 1), Sketch.stairs(Blocks.SPRUCE_STAIRS, away));
        sketch.set(wing(east, SPLIT - 1, 4, WING - 1), Blocks.BARREL);
        for (int up = 1; up <= 2; up++) {
            sketch.set(wing(east, SPLIT, UPPER + up, WING - 1), Blocks.STRIPPED_SPRUCE_WOOD);
        }
        for (int along : new int[] {12, 17}) {
            sketch.set(wing(east, along, UPPER - 1, 0), hanging());
            sketch.set(wing(east, along, ROOF, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis()));
            sketch.set(wing(east, along, ROOF - 1, 0), hanging());
        }
    }

    private void hall() {
        for (int right = 3; right <= 5; right++) {
            for (int up = 1; up <= 4; up++) {
                set(right, up, -6, Blocks.BRICKS);
                if (up == 1 || right != 4) {
                    set(right, up, -5, up == 4 ? Blocks.BRICK_SLAB : Blocks.BRICKS);
                }
            }
        }
        for (int up = 5; up < HALL; up++) {
            set(4, up, -6, Blocks.BRICKS);
        }
        set(4, 4, -5, Blocks.BRICK_SLAB);
        set(4, 3, -5, Blocks.IRON_BARS);
        sketch.set(stove(frame), Things.MOUNTAINS_SHARD.get());
        for (int right = 2; right <= 6; right++) {
            for (int out = -4; out <= -1; out++) {
                set(right, 1, out, right == 2 || right == 6 || out == -4 || out == -1 ? Blocks.RED_CARPET : Blocks.ORANGE_CARPET);
            }
        }
        set(3, 1, -2, Sketch.stairs(Blocks.DARK_OAK_STAIRS, frame.front()));
        set(5, 1, -2, Sketch.stairs(Blocks.DARK_OAK_STAIRS, frame.front()));
        set(4, 1, -2, Blocks.SPRUCE_FENCE);
        set(4, 2, -2, Blocks.SPRUCE_PRESSURE_PLATE);
        for (int[] pile : new int[][] {{2, 4}, {5, 3}, {-1, -5}}) {
            set(pile[0], 1, pile[1], Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()));
        }
        set(0, HALL - 1, 0, Blocks.CHAIN);
        set(0, HALL - 2, 0, hanging());
    }

    private void room(boolean east, boolean far, boolean upper, Object... what) {
        int from = far ? SPLIT + 1 : HALL + 1;
        int floor = upper ? UPPER + 1 : 1;
        for (int each = 0; each < what.length; each += 4) {
            BlockPos at = wing(east, from + (Integer) what[each], floor + (Integer) what[each + 1], (Integer) what[each + 2]);
            if (what[each + 3] instanceof Block block) {
                sketch.set(at, block);
            } else {
                sketch.set(at, (BlockState) what[each + 3]);
            }
        }
    }

    private void kitchen() {
        room(true, false, false, 0, 0, -3, Blocks.SMOKER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()), 1, 0, -3, Blocks.CAULDRON, 2, 0, -3, Blocks.BARREL, 3, 0, -3, Blocks.CRAFTING_TABLE, 2, 1, -3, Blocks.CANDLE,
                2, 0, 0, Blocks.SPRUCE_FENCE, 2, 1, 0, Blocks.SPRUCE_PRESSURE_PLATE);
        room(true, true, false, 0, 0, -3, Blocks.BARREL, 1, 0, -3, Blocks.BARREL, 0, 1, -3, Blocks.BARREL, 3, 0, -3, Blocks.HAY_BLOCK, 3, 0, -2, Blocks.HAY_BLOCK, 3, 1, -3, Blocks.HAY_BLOCK, 3, 0, 3, Blocks.OAK_LOG, 2, 0, 3, Blocks.OAK_LOG, 3, 1, 3, Blocks.OAK_LOG, 0, 0, 3, Blocks.COMPOSTER);
    }

    private void sleeping() {
        room(true, false, true, 0, 0, -3, Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()), 1, 0, -1, Blocks.BROWN_CARPET, 2, 0, -1, Blocks.BROWN_CARPET, 1, 0, 0, Blocks.BROWN_CARPET, 2, 0, 0, Blocks.BROWN_CARPET, 1, 0, -3, Blocks.SPRUCE_FENCE, 1, 1, -3, Blocks.CANDLE);
        sketch.bed(wing(true, HALL + 4, UPPER + 1, -2), frame.back(), Blocks.BROWN_BED);
        room(true, true, true, 1, 0, 0, Blocks.GRAY_CARPET, 2, 0, 0, Blocks.GRAY_CARPET, 1, 0, 1, Blocks.GRAY_CARPET, 2, 0, 1, Blocks.GRAY_CARPET, 2, 0, -3, Blocks.SPRUCE_FENCE, 2, 1, -3, Blocks.CANDLE);
        sketch.bed(wing(true, SPLIT + 2, UPPER + 1, -2), frame.back(), Blocks.WHITE_BED);
        sketch.bed(wing(true, SPLIT + 4, UPPER + 1, -2), frame.back(), Blocks.WHITE_BED);
    }

    private void shelves(boolean far, boolean upper, int along, int from, int to, int high) {
        for (int across = from; across <= to; across++) {
            for (int up = 0; up < high; up++) {
                room(false, far, upper, along, up, across, up == 1 && Works.mix(wing(false, along, up, across), 4) == 0 ? Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()) : Blocks.BOOKSHELF.defaultBlockState());
            }
        }
    }

    private void reading() {
        shelves(false, false, 0, -3, -2, 3);
        shelves(false, false, 3, -3, -2, 3);
        room(false, false, false, 1, 0, -3, Sketch.stairs(Blocks.SPRUCE_STAIRS, frame.left()), 2, 0, -3, Sketch.stairs(Blocks.SPRUCE_STAIRS, frame.left()), 1, 0, -1, Blocks.SPRUCE_FENCE, 1, 1, -1, Blocks.SPRUCE_PRESSURE_PLATE);
        shelves(true, false, 0, -3, -2, 3);
        room(false, true, false, 0, 0, 3, Blocks.CARTOGRAPHY_TABLE, 1, 0, 3, Blocks.SPRUCE_PLANKS, 2, 0, 3, Blocks.SPRUCE_PLANKS, 2, 1, 3, Blocks.CANDLE, 3, 0, 2, Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()), 3, 0, -3, Blocks.BARREL, 3, 1, -3, Blocks.FLOWER_POT);
    }

    private void upstairs() {
        for (int along = 0; along <= 3; along += 2) {
            shelves(false, true, along, -3, -1, 3);
        }
        for (int along = 0; along <= 3; along += 2) {
            shelves(true, true, along, -3, -1, 3);
            shelves(true, true, along, 1, 3, 3);
        }
        room(false, true, true, 3, 0, 1, Blocks.SPRUCE_FENCE, 3, 1, 1, Blocks.CANDLE, 1, 0, 2, Blocks.DECORATED_POT);
    }

    private void missing() {
        int middle = NORTH_TO - 9;
        for (int right = -CRAG; right <= CRAG; right++) {
            for (int out = NORTH_TO - CRAG - 4; out < NORTH_TO; out++) {
                double beyond = Math.hypot(Math.max(0, Math.abs(right) - 5), Math.max(0, NORTH_TO - 9 - out));
                int top = (int) Math.round(8.5 - beyond * 1.3 + Works.mix(frame.at(Math.floorDiv(right, 2), 0, Math.floorDiv(out, 2)), 4) - Math.max(0, out - NORTH_TO + 3) * 0.5);
                for (int up = top; up > top - 24; up--) {
                    BlockPos at = frame.at(right, up, out);
                    if (up < 0 && !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                        break;
                    }
                    sketch.set(at, up == top && Works.mix(at, 5) < 4 ? Blocks.SNOW_BLOCK : rock(at));
                }
            }
        }
        for (int right = -4; right <= 4; right++) {
            for (int out = NORTH_TO - 9; out < NORTH_TO; out++) {
                for (int up = 0; up <= 5; up++) {
                    boolean outer = Math.abs(right) == 4 || up == 5 || out == NORTH_TO - 9;
                    double scooped = Math.sqrt(right * right + Math.pow(out - middle, 2) + Math.pow(up - 2, 2));
                    if (scooped < SCOOP) {
                        set(right, up, out, Things.NOTHING.get());
                    } else {
                        set(right, up, out, up == 0 ? Blocks.SPRUCE_PLANKS : outer ? masonry(right, up, out) : Blocks.AIR);
                    }
                }
            }
        }
        int cut = NORTH_TO - 4;
        for (int right = -3; right <= 3; right++) {
            for (int up = 1; up <= 4; up++) {
                for (int out = cut; out >= NORTH_TO - 8; out--) {
                    set(right, up, out, Things.NOTHING.get());
                }
            }
        }
        set(-3, 1, NORTH_TO - 2, Blocks.BOOKSHELF);
        set(-3, 2, NORTH_TO - 2, Blocks.BOOKSHELF);
        set(-3, 1, NORTH_TO - 3, Blocks.BOOKSHELF);
        set(1, 1, NORTH_TO - 3, Blocks.SPRUCE_FENCE);
        set(1, 2, NORTH_TO - 3, Blocks.SPRUCE_PRESSURE_PLATE);
        set(2, 1, NORTH_TO - 3, Blocks.SPRUCE_PLANKS);
        set(2, 2, NORTH_TO - 3, Blocks.CANDLE);
        set(0, 0, NORTH_TO, Blocks.SPRUCE_PLANKS);
        sketch.door(draughty(frame), frame.front(), Blocks.SPRUCE_DOOR);
    }

    private void terrace() {
        for (int right = -2; right <= 2; right++) {
            for (int out = HALL + 1; out <= Peak.TERRACE; out++) {
                if (Math.abs(right) < 2 || mix(right, 0, out, 3) != 0) {
                    set(right, 0, out, mix(right, 0, out, 4) == 0 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
                }
            }
        }
        for (int right : new int[] {-2, 2}) {
            for (int up = 1; up <= 2; up++) {
                set(right, up, HALL + 1, Blocks.STONE_BRICK_WALL);
            }
            set(right, 3, HALL + 1, Blocks.LANTERN);
            for (int up = 1; up <= 2; up++) {
                set(right * 2, up, Peak.TERRACE - 3, Blocks.SPRUCE_FENCE);
            }
            set(right * 2, 3, Peak.TERRACE - 3, Things.WIND_FLAG.get().defaultBlockState().setValue(WindFlagBlock.CLOTH, right > 0 ? 1 : 3));
        }
    }

    private static void opens(ServerLevel level, BlockPos lectern, String key, int length) {
        List<Filterable<Component>> pages = IntStream.rangeClosed(1, length).mapToObj(page -> Filterable.passThrough((Component) Component.translatable(key + page, Component.translatable(key + "title").withStyle(ChatFormatting.BOLD)))).toList();
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Book"), "", 0, pages, true));
        book.set(DataComponents.CUSTOM_NAME, Component.translatable(key + "title").withStyle(style -> style.withItalic(false)));
        LecternBlock.tryPlaceBook(null, level, lectern, level.getBlockState(lectern), book);
    }

    static void furnish(ServerLevel level, Peak peak) {
        Frame frame = peak.frame();
        opens(level, pages(frame), "missing_pages.wayfarer.", 6);
        books(frame).forEach((book, at) -> opens(level, at, "books.wayfarer." + book + ".", 2));
        for (BlockPos at : BlockPos.betweenClosed(frame.at(-REACH / 2, 0, -REACH / 2), frame.at(REACH / 2, HIGH, REACH / 2))) {
            if (level.getBlockEntity(at) instanceof ChiseledBookShelfBlockEntity shelf) {
                for (int slot = 0; slot < shelf.getContainerSize(); slot++) {
                    if (Works.mix(at.above(slot), 3) != 0) {
                        shelf.setItem(slot, new ItemStack(Items.BOOK));
                    }
                }
            }
        }
    }
}
