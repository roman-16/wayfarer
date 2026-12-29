package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.town.DiggersLampBlock;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.TableSettingBlock;
import io.github.roman16.wayfarer.town.Tidy;
import io.github.roman16.wayfarer.town.Town;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

final class Mine {
    static final int HEAD_BLOCKS = 12;
    static final int HEAD_STEEP = 9;
    private static final int[] ALONG = {0, 16, -16, 24, -24, 32, -32};
    private static final int[] AWAY = {48, 56, 64};
    private static final int CORE = 1;
    private static final int FRAME_EVERY = 5;
    private static final int HEADROOM = 5;
    private static final int HUT_AWAY = 14;
    private static final int LAMP_EVERY = 8;
    private static final int LEAST_DEPTH = 16;
    private static final int RING = 3;
    private static final int SIDES = 4;
    private static final int STEPS_A_SIDE = 3;
    private static final int TREE_LAMPS = 12;
    private static final int TREE_LAMP_BLOCKS = 40;
    private static final int TREE_LAMP_TRIES = 96;
    private static final int TUNNEL_HIGH = 5;
    private static final int UPHILL = 3;
    private static final int WALL = Town.WELL_HALF;
    private static final int YARD = 7;

    private final BlockPos head;
    private final ServerLevel level;
    private final Town.Site site;

    private Mine(ServerLevel level, Town.Site site, BlockPos head) {
        this.head = head;
        this.level = level;
        this.site = site;
    }

    record Spot(BlockPos at, int spread) {}

    static List<Spot> spots(Land land, Town.Site site) {
        Direction gate = site.gate();
        List<BlockPos> places = new ArrayList<>();
        for (int away : AWAY) {
            for (int along : ALONG) {
                places.add(site.middle().relative(gate, away).relative(gate.getClockWise(), along));
            }
        }
        return places.parallelStream().map(at -> at.atY(land.surface(at.getX(), at.getZ()))).filter(at -> at.getY() - site.middle().getY() >= LEAST_DEPTH && land.dry(at.getX(), at.getZ(), HEAD_BLOCKS))
                .map(at -> new Spot(at, land.spread(at.getX(), at.getZ(), HEAD_BLOCKS))).sorted(Comparator.comparingInt(Spot::spread)).toList();
    }

    static void raise(ServerLevel level, Town.Site site, BlockPos near) {
        BlockPos head = middling(level, near, WALL);
        Mine mine = new Mine(level, site, head);
        Direction door = mine.door();
        Works.clear(level, head.above(), HEAD_BLOCKS, 24);
        Forest.Home home = mine.home(door);
        mine.well(door);
        mine.tunnel();
        Works.ease(level, head.relative(door, WALL), door, 2);
        mine.yard(door, home);
        mine.roof(door);
        mine.hut(home);
        mine.lampsInTheTrees();
        Tidy.town(site);
        Forest forest = Forest.of(level.getServer());
        forest.raiseHead(head, home);
        forest.show(level.getServer());
    }

    private static BlockPos middling(ServerLevel level, BlockPos near, int half) {
        int[] heights = BlockPos.betweenClosedStream(near.offset(-half, 0, -half), near.offset(half, 0, half)).mapToInt(at -> Land.ground(level, at.getX(), at.getZ()).getY()).sorted().toArray();
        return near.atY(heights[heights.length / 2]);
    }

    private int rise(BlockPos from, Direction way, int away) {
        BlockPos front = from.relative(way, away);
        return Land.ground(level, front.getX(), front.getZ()).getY() - from.getY();
    }

    private static int slope(int rise) {
        return rise > 0 ? rise * UPHILL : -rise;
    }

    private Direction door() {
        return Direction.Plane.HORIZONTAL.stream().filter(way -> way != site.gate().getOpposite()).min(Comparator.comparingInt(way -> slope(rise(head, way, WALL + YARD / 2)))).orElse(site.gate());
    }

    private void set(BlockPos at, Block block) {
        Works.set(level, at, block);
    }

    private void set(BlockPos at, BlockState state) {
        Works.set(level, at, state);
    }

    private void lamp(BlockPos at, boolean hanging) {
        set(at, Things.DIGGERS_LAMP.get().defaultBlockState().setValue(LanternBlock.HANGING, hanging).setValue(DiggersLampBlock.LIGHT, Town.hung(site, at)));
    }

    private static BlockState stair(Block block, Direction facing, boolean upside) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, upside ? Half.TOP : Half.BOTTOM);
    }

    private static BlockState slab(Block block, boolean top) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    private static BlockState log(Block block, Direction.Axis axis) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private static Block stone(BlockPos at) {
        int mix = Works.mix(at, 9);
        return mix < 2 ? Blocks.MOSSY_COBBLESTONE : mix < 5 ? Blocks.COBBLESTONE : mix < 7 ? Blocks.STONE : mix == 7 ? Blocks.ANDESITE : Blocks.STONE_BRICKS;
    }

    private static Block floor(BlockPos at) {
        int mix = Works.mix(at, 7);
        return mix < 3 ? Blocks.STONE_BRICKS : mix < 5 ? Blocks.COBBLESTONE : mix == 5 ? Blocks.CRACKED_STONE_BRICKS : Blocks.GRAVEL;
    }

    private Direction exit() {
        Direction across = site.gate().getClockWise();
        int along = (head.getX() - site.middle().getX()) * across.getStepX() + (head.getZ() - site.middle().getZ()) * across.getStepZ();
        return along == 0 ? site.gate().getOpposite() : along > 0 ? across.getOpposite() : across;
    }

    private record Turn(Direction first, boolean clockwise) {
        Direction side(int step) {
            Direction side = first;
            for (int turn = 0; turn < Math.floorMod(step / STEPS_A_SIDE, SIDES); turn++) {
                side = clockwise ? side.getClockWise() : side.getCounterClockWise();
            }
            return side;
        }

        Direction along(Direction side) {
            return clockwise ? side.getClockWise() : side.getCounterClockWise();
        }
    }

    private Turn turn(Direction door, int drop) {
        List<Turn> turns = List.of(new Turn(door.getClockWise(), true), new Turn(door.getCounterClockWise(), false), new Turn(door.getOpposite(), true), new Turn(door.getOpposite(), false));
        return turns.stream().filter(turn -> IntStream.rangeClosed(1, STEPS_A_SIDE + 1).noneMatch(back -> turn.side(drop - back) == exit())).findFirst().orElse(turns.getFirst());
    }

    private void well(Direction door) {
        int rim = site.middle().getY();
        int drop = head.getY() - rim;
        for (int y = head.getY(); y >= rim; y--) {
            for (int dx = -WALL; dx <= WALL; dx++) {
                for (int dz = -WALL; dz <= WALL; dz++) {
                    BlockPos at = head.offset(dx, 0, dz).atY(y);
                    boolean wall = Math.max(Math.abs(dx), Math.abs(dz)) == WALL;
                    set(at, y == rim || y == head.getY() && !wall ? floor(at) : wall ? stone(at) : Blocks.AIR);
                }
            }
        }
        core(rim);
        Turn turn = turn(door, drop);
        for (int step = 0; step < drop; step++) {
            Direction side = turn.side(step);
            Direction along = turn.along(side);
            int y = head.getY() - step;
            for (int wide = CORE + 1; wide <= RING; wide++) {
                BlockPos at = head.atY(y).relative(side, wide).relative(along, step % STEPS_A_SIDE - 1);
                carve(at, y);
                Block kind = Works.mix(at, 5) == 0 ? Blocks.STONE_BRICK_STAIRS : Blocks.COBBLESTONE_STAIRS;
                set(at, stair(kind, along.getOpposite(), false));
                prop(at.below(), rim);
            }
            if (step % STEPS_A_SIDE == STEPS_A_SIDE - 1 && step < drop - 1) {
                for (int out = CORE + 1; out <= RING; out++) {
                    for (int ahead = CORE + 1; ahead <= RING; ahead++) {
                        BlockPos at = head.atY(y - 1).relative(side, out).relative(along, ahead);
                        carve(at, y - 1);
                        set(at, Blocks.SPRUCE_PLANKS);
                        prop(at.below(), rim);
                    }
                }
            }
        }
    }

    private void carve(BlockPos step, int y) {
        for (int up = 1; up <= HEADROOM && y + up <= head.getY() + HEADROOM; up++) {
            set(step.above(up), Blocks.AIR);
        }
    }

    private void prop(BlockPos under, int rim) {
        set(under, Blocks.STRIPPED_SPRUCE_WOOD);
        for (int y = under.getY() - 1; under.getY() - rim <= STEPS_A_SIDE && y > rim; y--) {
            set(under.atY(y), stone(under.atY(y)));
        }
    }

    private void core(int rim) {
        for (int y = rim + 1; y <= head.getY() + 1; y++) {
            for (int dx = -CORE; dx <= CORE; dx++) {
                for (int dz = -CORE; dz <= CORE; dz++) {
                    BlockPos at = head.offset(dx, 0, dz).atY(y);
                    boolean corner = dx != 0 && dz != 0;
                    boolean middle = dx == 0 && dz == 0;
                    if (corner) {
                        set(at, Blocks.STRIPPED_OAK_LOG);
                    } else if (!middle) {
                        Works.join(level, at, Blocks.SPRUCE_FENCE.defaultBlockState());
                    } else if ((head.getY() - y) % LAMP_EVERY == LAMP_EVERY / 2 && y > rim + 1) {
                        set(at.above(), Blocks.CHAIN);
                        lamp(at, true);
                    } else {
                        set(at, Blocks.CHAIN);
                    }
                }
            }
        }
        set(head, Blocks.CHAIN);
    }

    private void tunnel() {
        Town.Way way = new Town.Way(site, head);
        BlockPos rim = head.atY(site.middle().getY());
        BlockPos bend = way.bend();
        Direction inward = site.gate().getOpposite();
        leg(site.gateway().relative(inward, 1), bend, site.gate());
        if (!bend.equals(rim)) {
            leg(bend, rim, exit().getOpposite());
            hollow(bend, 1);
        }
        hollow(site.gateway().relative(inward, 1), 1);
        for (int out = WALL - 1; out <= WALL + 1; out++) {
            slice(rim.relative(exit(), out), exit(), true);
        }
    }

    private void leg(BlockPos from, BlockPos to, Direction way) {
        int length = from.distManhattan(to) - (to.equals(head.atY(to.getY())) ? WALL : 0);
        for (int step = 0; step <= length; step++) {
            BlockPos middle = from.relative(way, step);
            slice(middle, way, false);
            if (step % FRAME_EVERY == 2) {
                frame(middle, way);
            }
            if (step % (FRAME_EVERY * 2) == 2) {
                lamp(middle.above(TUNNEL_HIGH - 1), true);
            }
        }
    }

    private void hollow(BlockPos middle, int half) {
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                for (int up = 1; up < TUNNEL_HIGH; up++) {
                    set(middle.offset(dx, up, dz), Blocks.AIR);
                }
            }
        }
    }

    private void slice(BlockPos middle, Direction way, boolean opening) {
        Direction side = way.getClockWise();
        for (int across = -2; across <= 2; across++) {
            for (int up = 0; up <= TUNNEL_HIGH; up++) {
                BlockPos at = middle.relative(side, across).above(up);
                boolean shell = up == 0 || up == TUNNEL_HIGH || Math.abs(across) == 2;
                if (!shell) {
                    set(at, Blocks.AIR);
                } else if (!opening && (up == 0 || !open(at))) {
                    set(at, up == 0 ? floor(at) : stone(at));
                }
            }
        }
    }

    private boolean open(BlockPos at) {
        return Direction.Plane.HORIZONTAL.stream().filter(way -> level.getBlockState(at.relative(way)).is(Blocks.SPRUCE_PLANKS)).count() > 2;
    }

    private void frame(BlockPos middle, Direction way) {
        Direction side = way.getClockWise();
        for (int across = -2; across <= 2; across++) {
            for (int up = 1; Math.abs(across) == 2 && up < TUNNEL_HIGH; up++) {
                set(middle.relative(side, across).above(up), Blocks.STRIPPED_SPRUCE_LOG);
            }
            set(middle.relative(side, across).above(TUNNEL_HIGH), log(Blocks.STRIPPED_SPRUCE_LOG, side.getAxis()));
        }
    }

    private void roof(Direction door) {
        Direction side = door.getClockWise();
        for (int right = -WALL; right <= WALL; right++) {
            for (int out = -WALL; out <= WALL; out++) {
                BlockPos ground = head.relative(side, right).relative(door, out);
                boolean wall = Math.max(Math.abs(right), Math.abs(out)) == WALL;
                boolean corner = Math.abs(right) == WALL && Math.abs(out) == WALL;
                if (wall) {
                    Works.foot(level, ground, stone(ground).defaultBlockState());
                    set(ground, corner ? Blocks.STONE_BRICKS : stone(ground));
                }
                for (int up = 1; up <= HEADROOM - 1; up++) {
                    BlockPos at = ground.above(up);
                    boolean opening = out == WALL && Math.abs(right) <= 1 && up <= 3;
                    boolean slit = !corner && up == 2 && (Math.abs(out) == WALL ? Math.abs(right) == 3 : Math.abs(out) == 2);
                    if (wall) {
                        set(at, corner ? Blocks.STRIPPED_OAK_LOG : opening ? Blocks.AIR : slit ? Blocks.SPRUCE_FENCE : up <= 2 ? stone(at) : Blocks.SPRUCE_PLANKS);
                    } else if (Math.max(Math.abs(right), Math.abs(out)) > CORE || up > 1) {
                        set(at, Blocks.AIR);
                    }
                }
            }
        }
        for (int right = -WALL - 1; right <= WALL + 1; right++) {
            int up = HEADROOM + WALL - Math.abs(right);
            for (int out = -WALL - 1; out <= WALL + 1; out++) {
                BlockPos at = head.relative(side, right).relative(door, out).above(up);
                set(at, right == 0 ? slab(Blocks.SPRUCE_SLAB, false) : stair(Works.mix(at, 6) == 0 ? Blocks.COBBLESTONE_STAIRS : Blocks.SPRUCE_STAIRS, right < 0 ? side : side.getOpposite(), false));
                if (Math.abs(out) == WALL && Math.abs(right) < WALL) {
                    for (int fill = HEADROOM; fill < up; fill++) {
                        set(at.atY(head.getY() + fill), fill == HEADROOM ? log(Blocks.STRIPPED_OAK_LOG, side.getAxis()) : Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                }
            }
        }
        for (int right : new int[] {-2, 2}) {
            for (int up = 1; up <= 3; up++) {
                set(head.relative(side, right).relative(door, WALL).above(up), Blocks.STRIPPED_OAK_LOG);
            }
            set(head.relative(side, right * 2).relative(door, WALL + 1).above(1), Works.mix(head.relative(side, right), 2) == 0 ? Blocks.BARREL : Blocks.OAK_LOG);
        }
        BlockPos beam = head.above(HEADROOM);
        for (int out = -WALL; out <= WALL; out++) {
            set(beam.relative(door, out), log(Blocks.STRIPPED_OAK_LOG, door.getAxis()));
        }
        lamp(beam.relative(door, RING).below(), true);
        lamp(beam.relative(door, -RING).below(), true);
        for (int right : new int[] {-3, 3}) {
            BlockPos shelf = head.relative(side, right).relative(door, RING).above();
            if (!level.getBlockState(shelf.below()).isAir() && !(level.getBlockState(shelf.below()).getBlock() instanceof StairBlock)) {
                set(shelf, Blocks.BARREL);
                lamp(shelf.above(), false);
            }
        }
    }

    private Forest.Home home(Direction door) {
        Direction side = door.getClockWise();
        Direction towards = List.of(side, side.getOpposite()).stream().min(Comparator.comparingInt(way -> slope(rise(head, way, HUT_AWAY)))).orElse(side);
        BlockPos beside = head.relative(towards, HUT_AWAY).relative(door, 1);
        Works.clear(level, beside.above(), HEAD_BLOCKS, 24);
        return new Forest.Home(middling(level, beside, WALL), door);
    }

    private void hut(Forest.Home home) {
        Direction front = home.facing();
        Direction right = front.getClockWise();
        for (int a = -4; a <= 4; a++) {
            for (int out = -3; out <= 5; out++) {
                BlockPos ground = home.at(a, 0, out);
                boolean porch = out > 3;
                boolean wall = !porch && (Math.abs(a) == 4 || Math.abs(out) == 3);
                boolean corner = Math.abs(a) == 4 && Math.abs(out) == 3;
                Works.foot(level, ground, wall || porch ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.DIRT.defaultBlockState());
                set(ground, porch ? Blocks.SPRUCE_PLANKS : wall ? stone(ground) : Blocks.OAK_PLANKS);
                for (int up = 1; up <= 8; up++) {
                    BlockPos at = home.at(a, up, out);
                    boolean built = wall && up <= 3;
                    set(at, !built ? Blocks.AIR.defaultBlockState() : corner ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                            : up == 1 ? stone(at).defaultBlockState() : log(Works.mix(at, 4) == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_LOG, Math.abs(a) == 4 ? front.getAxis() : right.getAxis()));
                }
            }
        }
        thatch(home, front);
        for (int a : new int[] {-2, 2}) {
            set(home.at(a, 2, 3), Blocks.GLASS_PANE);
            set(home.at(a, 2, -3), Blocks.GLASS_PANE);
        }
        set(home.at(-4, 2, 0), Blocks.GLASS_PANE);
        door(home.at(0, 1, 3), front);
        for (int a : new int[] {-4, 4}) {
            for (int up = 1; up <= 3; up++) {
                set(home.at(a, up, 5), up == 1 ? Blocks.STONE_BRICK_WALL : Blocks.SPRUCE_FENCE);
            }
        }
        furnish(home, front, right);
        for (BlockPos at : BlockPos.betweenClosed(home.at(-5, 1, -4), home.at(5, 4, 6))) {
            BlockState state = level.getBlockState(at);
            if (state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS) || state.is(Blocks.GLASS_PANE)) {
                level.setBlock(at, Block.updateFromNeighbourShapes(state, level, at), Block.UPDATE_CLIENTS);
            }
        }
    }

    private void thatch(Forest.Home home, Direction front) {
        for (int a = -5; a <= 5; a++) {
            for (int out = -4; out <= 6; out++) {
                boolean porch = out > 4;
                int up = porch ? 4 : 8 - Math.abs(out);
                BlockPos at = home.at(a, up, out);
                set(at, out == 0 ? slab(Blocks.DARK_OAK_SLAB, false) : porch ? slab(Blocks.DARK_OAK_SLAB, out == 5) : stair(Works.mix(at, 7) == 0 ? Blocks.MOSSY_COBBLESTONE_STAIRS : Blocks.DARK_OAK_STAIRS, out > 0 ? front.getOpposite() : front, false));
                if (Math.abs(a) == 4 && Math.abs(out) < 4) {
                    for (int fill = 4; fill < up; fill++) {
                        set(home.at(a, fill, out), Blocks.SPRUCE_PLANKS);
                    }
                }
                if (Math.abs(a) < 4 && Math.abs(out) == 3) {
                    set(home.at(a, 4, out), Blocks.STRIPPED_SPRUCE_LOG);
                }
            }
        }
        for (int up = 1; up <= 9; up++) {
            set(home.at(3, up, -2), up <= 8 ? Blocks.BRICKS : Blocks.BRICK_WALL);
        }
    }

    private void door(BlockPos at, Direction front) {
        BlockState low = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, front.getOpposite()).setValue(DoorBlock.OPEN, true);
        set(at, low.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(at.above(), low.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void furnish(Forest.Home home, Direction front, Direction right) {
        Direction back = front.getOpposite();
        set(home.at(3, 1, -1), Blocks.SMOKER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, right.getOpposite()));
        set(home.at(3, 1, 0), Blocks.BARREL);
        set(home.at(3, 2, 0), Blocks.POTTED_OXEYE_DAISY);
        set(home.at(2, 1, 2), slab(Blocks.SPRUCE_SLAB, true));
        set(home.at(3, 1, 2), Blocks.BARREL);
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, back);
        set(home.at(-3, 1, -1), bed.setValue(BedBlock.PART, BedPart.FOOT));
        set(home.at(-3, 1, -2), bed.setValue(BedBlock.PART, BedPart.HEAD));
        for (int a = -1; a <= 1; a++) {
            set(home.at(a, 1, -1), a == 0 ? slab(Blocks.OAK_SLAB, true) : stair(Blocks.OAK_STAIRS, a < 0 ? right.getOpposite() : right, true));
        }
        set(home.at(0, 1, 0), stair(Blocks.SPRUCE_STAIRS, front, false));
        setting(home, 0, TableSettingBlock.Food.STEW);
        set(home.at(-3, 1, 2), Blocks.BOOKSHELF);
        set(home.at(-2, 1, 4), stair(Blocks.SPRUCE_STAIRS, back, false));
        set(home.at(-3, 1, 4), stair(Blocks.SPRUCE_STAIRS, back, false));
        Works.foot(level, home.at(4, 0, 6), Blocks.COBBLESTONE.defaultBlockState());
        for (int up = 0; up <= 4; up++) {
            set(home.at(4, up, 6), up == 0 ? Blocks.COBBLESTONE : Blocks.STRIPPED_OAK_LOG);
        }
        set(home.at(3, 4, 6), log(Blocks.STRIPPED_OAK_LOG, right.getAxis()));
        set(home.lamp(), Things.DIGGERS_LAMP.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
        Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(home.at(-2, 1, 4)).add(0, 0.5, 0), front.toYRot(), person -> {
            person.who(Person.Who.OLD_WOMAN);
            person.posture(Person.Posture.SITTING);
        });
    }

    private void setting(Forest.Home home, int a, TableSettingBlock.Food food) {
        set(home.at(a, 2, -1), Things.TABLE_SETTING.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, home.facing()).setValue(TableSettingBlock.FOOD, food));
    }

    static void layTable(ServerLevel level, Forest.Home home) {
        for (int a = -1; a <= 1; a++) {
            level.setBlockAndUpdate(home.at(a, 2, -1), Things.TABLE_SETTING.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, home.facing()).setValue(TableSettingBlock.FOOD, TableSettingBlock.Food.STEW));
        }
    }

    static BlockPos sill(Forest.Home home) {
        return home.at(2, 2, 2);
    }

    static BlockPos fire(Forest.Home home) {
        return home.at(-1, 1, 9);
    }

    private void yard(Direction door, Forest.Home home) {
        BlockPos fire = fire(home);
        BlockPos ground = Land.ground(level, fire.getX(), fire.getZ());
        set(ground, Blocks.HAY_BLOCK);
        level.setBlockAndUpdate(ground.above(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
        for (Direction way : Direction.Plane.HORIZONTAL) {
            BlockPos seat = Land.ground(level, fire.relative(way, 2).getX(), fire.relative(way, 2).getZ()).above();
            if (way != home.facing().getOpposite()) {
                set(seat, log(Blocks.STRIPPED_SPRUCE_LOG, way.getClockWise().getAxis()));
            }
        }
        path(home.at(0, 0, 6), fire);
        path(fire, head.relative(door, WALL + 2));
        for (int a = -3; a <= 1; a++) {
            for (int out : new int[] {-6, -7}) {
                BlockPos soil = Land.ground(level, home.at(a, 0, out).getX(), home.at(a, 0, out).getZ());
                set(soil, Blocks.FARMLAND);
                set(soil.above(), Blocks.CARROTS.defaultBlockState().setValue(CropBlock.AGE, Works.mix(soil, 8)));
            }
        }
        for (int stack = 0; stack < 6; stack++) {
            BlockPos wood = home.at(5, 0, -2 + stack % 3);
            BlockPos foot = Land.ground(level, wood.getX(), wood.getZ()).above(1 + stack / 3);
            set(foot, log(stack == 4 ? Blocks.BIRCH_LOG : Blocks.OAK_LOG, home.facing().getClockWise().getAxis()));
        }
    }

    private void path(BlockPos from, BlockPos to) {
        int steps = Math.max(Math.abs(to.getX() - from.getX()), Math.abs(to.getZ() - from.getZ()));
        for (int step = 0; step <= steps; step++) {
            int x = from.getX() + Math.round((to.getX() - from.getX()) * step / (float) Math.max(1, steps));
            int z = from.getZ() + Math.round((to.getZ() - from.getZ()) * step / (float) Math.max(1, steps));
            for (int[] beside : new int[][] {{0, 0}, {1, 0}, {0, 1}}) {
                BlockPos ground = Land.ground(level, x + beside[0], z + beside[1]);
                BlockState top = level.getBlockState(ground);
                if (top.is(BlockTags.DIRT) && level.getBlockState(ground.above()).canBeReplaced()) {
                    set(ground.above(), Blocks.AIR);
                    set(ground, Works.mix(ground, 5) == 0 ? Blocks.COARSE_DIRT : Works.mix(ground, 5) == 1 ? Blocks.GRAVEL : Blocks.DIRT_PATH);
                }
            }
        }
    }

    private void lampsInTheTrees() {
        RandomSource random = RandomSource.create(head.asLong());
        int hung = 0;
        for (int each = 0; each < TREE_LAMP_TRIES && hung < TREE_LAMPS; each++) {
            int x = head.getX() + random.nextInt(TREE_LAMP_BLOCKS * 2) - TREE_LAMP_BLOCKS;
            int z = head.getZ() + random.nextInt(TREE_LAMP_BLOCKS * 2) - TREE_LAMP_BLOCKS;
            hung += level.isLoaded(new BlockPos(x, head.getY(), z)) && Town.hangLamp(level, site, x, z) ? 1 : 0;
        }
    }
}
