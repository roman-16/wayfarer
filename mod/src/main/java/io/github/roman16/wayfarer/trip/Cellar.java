package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class Cellar {
    static final String GUARDS = "wayfarer.guard";
    static final int DOWN = 5;
    private static final String PAID = "wayfarer_paid";
    private static final int DEEP = 4;
    private static final int HIGH = 4;
    private static final int TALL = 24;
    private static final int TREES = 14;
    private static final int WELL = 2;
    private static final int WIDE = 5;
    private static final int WOODS = 20;

    private Cellar() {}

    static Frame frame(Trip.Station station) {
        return new Frame(station.at(), station.facing().getOpposite());
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Trip.Station stands = new Trip.Station(base, station.facing(), true);
        Frame frame = frame(stands);
        Works.clear(level, base.above(), WIDE + DEEP + 3, TALL);
        Sketch sketch = new Sketch();
        ground(level, sketch, frame);
        cellar(sketch, frame);
        hall(sketch, frame);
        upstairs(sketch, frame);
        roof(sketch, frame);
        yard(level, sketch, frame);
        sketch.raise(level, Integer.MAX_VALUE);
        woods(level, frame);
        book(level, frame);
        people(level, frame);
        return base;
    }

    private static Block timber(BlockPos at) {
        return Works.mix(at, 5) == 0 ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.DARK_OAK_PLANKS;
    }

    private static Block stone(BlockPos at) {
        int mix = Works.mix(at, 6);
        return mix < 3 ? Blocks.COBBLED_DEEPSLATE : mix < 5 ? Blocks.DEEPSLATE_BRICKS : Blocks.TUFF;
    }

    private static void ground(ServerLevel level, Sketch sketch, Frame frame) {
        for (int right = -WIDE - 5; right <= WIDE + 5; right++) {
            for (int out = -DEEP - 6; out <= DEEP + 6; out++) {
                BlockPos at = frame.at(right, 0, out);
                BlockPos ground = Land.ground(level, at.getX(), at.getZ());
                int beyond = Math.max(0, Math.max(Math.abs(right) - WIDE - 2, Math.abs(out) - DEEP - 3));
                int target = Mth.clamp(ground.getY(), at.getY() - beyond, at.getY() + beyond);
                for (int y = target + HIGH * 2; y > target; y--) {
                    sketch.set(at.atY(y), Blocks.AIR);
                }
                for (int y = target; y > ground.getY(); y--) {
                    sketch.set(at.atY(y), Blocks.DIRT);
                }
                sketch.set(at.atY(target), Works.mix(at, 3) == 0 ? Blocks.COARSE_DIRT : Works.mix(at, 5) == 1 ? Blocks.PODZOL : Blocks.GRASS_BLOCK);
            }
        }
    }

    private static void cellar(Sketch sketch, Frame frame) {
        for (int right = -WIDE; right <= WIDE; right++) {
            for (int out = -DEEP; out <= DEEP; out++) {
                boolean wall = Math.abs(right) == WIDE || Math.abs(out) == DEEP;
                for (int down = -DOWN - 1; down < 0; down++) {
                    BlockPos at = frame.at(right, down, out);
                    sketch.set(at, wall || down == -DOWN - 1 ? stone(at) : Blocks.AIR);
                }
                BlockPos floor = frame.at(right, 0, out);
                sketch.set(floor, wall ? stone(floor) : Blocks.SPRUCE_PLANKS);
            }
        }
        for (int right = -WIDE + 1; right < WIDE; right++) {
            for (int down = -DOWN; down < -1; down++) {
                sketch.set(frame.at(right, down, 0), right == -2 && down < -DOWN + 2 ? Blocks.AIR : Blocks.IRON_BARS);
            }
            sketch.set(frame.at(right, -1, 0), Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()));
        }
        sketch.door(frame.at(-2, -DOWN, 0), frame.front(), Blocks.DARK_OAK_DOOR);
        for (int step = 0; step < DOWN; step++) {
            sketch.set(frame.at(WIDE - 1 - step, -1 - step, DEEP - 1), Sketch.stairs(Blocks.COBBLED_DEEPSLATE_STAIRS, frame.right()));
            for (int up = -step; up <= Math.min(0, 2 - step); up++) {
                sketch.set(frame.at(WIDE - 1 - step, up, DEEP - 1), Blocks.AIR);
            }
            for (int under = -2 - step; under >= -DOWN; under--) {
                sketch.set(frame.at(WIDE - 1 - step, under, DEEP - 1), Blocks.COBBLED_DEEPSLATE);
            }
        }
        for (int right : new int[] {-3, 0, 3}) {
            sketch.set(frame.at(right, -DOWN, -2), Blocks.HAY_BLOCK);
        }
        sketch.set(frame.at(4, -DOWN, -3), Blocks.CAULDRON);
        sketch.set(frame.at(-4, -DOWN, 3), Blocks.BARREL);
        sketch.set(frame.at(-4, -DOWN, 2), Blocks.BARREL);
        sketch.set(frame.at(1, -2, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int right = WELL - 1; right <= WELL + 1; right++) {
            for (int out = 1; out <= 3; out++) {
                for (int down = 0; down >= -DOWN - 1; down--) {
                    BlockPos at = frame.at(right, down, -DEEP - out);
                    boolean shaft = right == WELL && out < 3 && down >= -DOWN;
                    sketch.set(at, shaft ? Blocks.AIR : stone(at));
                }
            }
        }
        for (int down = -DOWN; down < 0; down++) {
            sketch.set(frame.at(WELL, down, -DEEP - 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, frame.right()));
        }
        sketch.door(frame.at(WELL, -DOWN, -DEEP), frame.back(), Blocks.SPRUCE_DOOR);
        sketch.set(frame.at(WELL, 0, -DEEP - 2), Blocks.SPRUCE_TRAPDOOR);
        sketch.set(frame.at(WELL, 0, -DEEP - 1), Blocks.SPRUCE_TRAPDOOR);
    }

    private static void hall(Sketch sketch, Frame frame) {
        storey(sketch, frame, 1, DEEP);
        sketch.door(frame.at(0, 1, DEEP), frame.front(), Blocks.DARK_OAK_DOOR);
        sketch.set(frame.at(0, 0, DEEP + 1), Blocks.COBBLED_DEEPSLATE);
        for (int each = 0; each < 3; each++) {
            sketch.set(frame.at(-1 + each, 1, 0), Blocks.DARK_OAK_FENCE);
            sketch.set(frame.at(-1 + each, 2, 0), Blocks.SPRUCE_PRESSURE_PLATE);
        }
        sketch.set(frame.at(0, 1, -1), Sketch.stairs(Blocks.DARK_OAK_STAIRS, frame.back()));
        sketch.set(frame.at(1, 1, 1), Sketch.stairs(Blocks.DARK_OAK_STAIRS, frame.front()));
        for (int out = -2; out <= 0; out++) {
            sketch.set(frame.at(-WIDE + 1, 0, out), Blocks.COBBLED_DEEPSLATE);
            sketch.set(frame.at(-WIDE + 1, 1, out), out == -1 ? Blocks.CAMPFIRE : Blocks.COBBLED_DEEPSLATE);
            sketch.set(frame.at(-WIDE + 1, 2, out), out == -1 ? Blocks.AIR : Blocks.COBBLED_DEEPSLATE_WALL);
            sketch.set(frame.at(-WIDE + 1, 3, out), Blocks.DEEPSLATE_BRICKS);
        }
        for (int step = 0; step <= HIGH; step++) {
            BlockPos stair = frame.at(WIDE - 1, 1 + step, -2 + step);
            sketch.set(stair, Sketch.stairs(Blocks.DARK_OAK_STAIRS, frame.front()));
            for (int up = step + 2; up <= HIGH + 1; up++) {
                sketch.set(frame.at(WIDE - 1, up, -2 + step), Blocks.AIR);
            }
        }
        sketch.set(frame.at(-2, HIGH, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        sketch.set(frame.at(2, 1, -3), Blocks.BARREL);
        sketch.set(frame.at(1, 1, -3), Blocks.CRAFTING_TABLE);
    }

    private static void storey(Sketch sketch, Frame frame, int from, int front) {
        for (int right = -WIDE; right <= WIDE; right++) {
            for (int out = -DEEP; out <= front; out++) {
                boolean wall = Math.abs(right) == WIDE || out == -DEEP || out == front;
                boolean corner = Math.abs(right) == WIDE && (out == -DEEP || out == front);
                for (int up = 0; up < HIGH; up++) {
                    BlockPos at = frame.at(right, from + up, out);
                    boolean window = up == 1 && (Math.abs(right) == 3 && Math.abs(out) >= DEEP || Math.abs(right) == WIDE && (out == -2 || out == 2));
                    if (!wall) {
                        sketch.set(at, Blocks.AIR);
                    } else if (corner) {
                        sketch.set(at, Blocks.DARK_OAK_LOG);
                    } else {
                        sketch.set(at, window ? Blocks.YELLOW_STAINED_GLASS_PANE : timber(at));
                    }
                }
                sketch.set(frame.at(right, from + HIGH, out), wall ? Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()) : Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }
    }

    private static void upstairs(Sketch sketch, Frame frame) {
        storey(sketch, frame, HIGH + 2, DEEP + 1);
        for (int right = -WIDE; right <= WIDE; right++) {
            sketch.set(frame.at(right, HIGH + 1, DEEP + 1), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()));
            if (Math.abs(right) < WIDE) {
                sketch.set(frame.at(right, HIGH + 1, DEEP), Blocks.SPRUCE_PLANKS);
            }
        }
        sketch.set(lectern(frame), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, frame.right()));
        sketch.bed(bed(frame), frame.back(), Blocks.BLACK_BED);
        sketch.bed(frame.at(0, HIGH + 2, -2), frame.back(), Blocks.RED_BED);
        sketch.set(frame.at(-3, HIGH + 2, -3), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
        sketch.set(frame.at(-1, HIGH + 2, -3), Blocks.BARREL);
        sketch.set(frame.at(-1, HIGH * 2 + 1, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    static BlockPos lectern(Frame frame) {
        return frame.at(-WIDE + 1, HIGH + 2, 2);
    }

    static BlockPos bed(Frame frame) {
        return frame.at(-2, HIGH + 2, -2);
    }

    static BlockPos seat(Frame frame) {
        return frame.at(0, 1, -1);
    }

    static BlockPos cell(Frame frame) {
        return frame.at(0, -DOWN, -2);
    }

    static List<BlockPos> rounds(Frame frame) {
        return List.of(frame.at(WIDE + 3, 1, DEEP + 3), frame.at(WIDE + 3, 1, -DEEP - 5), frame.at(-WIDE - 3, 1, -DEEP - 5), frame.at(-WIDE - 3, 1, DEEP + 3));
    }

    static BlockPos porch(Frame frame) {
        return frame.at(-2, 1, DEEP + 3);
    }

    private static void roof(Sketch sketch, Frame frame) {
        int foot = HIGH * 2 + 2;
        for (int out = -DEEP - 1; out <= DEEP + 2; out++) {
            for (int right = -WIDE - 1; right <= WIDE + 1; right++) {
                int up = foot + WIDE + 1 - Math.abs(right);
                Direction way = right < 0 ? frame.right() : frame.left();
                sketch.set(frame.at(right, up, out), right == 0 ? Blocks.DARK_OAK_SLAB.defaultBlockState() : Sketch.stairs(Blocks.DARK_OAK_STAIRS, way));
                boolean gable = out == -DEEP || out == DEEP + 1;
                for (int y = foot + 1; gable && y < up; y++) {
                    sketch.set(frame.at(right, y, out), right == 0 && y == foot + 2 ? Blocks.YELLOW_STAINED_GLASS_PANE.defaultBlockState() : timber(frame.at(right, y, out)).defaultBlockState());
                }
            }
        }
        for (int up = 2; up <= foot + 6; up++) {
            sketch.set(frame.at(-WIDE - 1, up, -1), up % 5 == 0 ? Blocks.TUFF : Blocks.COBBLED_DEEPSLATE);
        }
        sketch.set(frame.at(-WIDE - 1, 0, -1), Blocks.COBBLED_DEEPSLATE);
        sketch.set(frame.at(-WIDE - 1, 1, -1), Blocks.COBBLED_DEEPSLATE);
        sketch.set(frame.at(-WIDE - 1, foot + 7, -1), Blocks.CAMPFIRE);
    }

    private static void yard(ServerLevel level, Sketch sketch, Frame frame) {
        for (int right : new int[] {-3, 3}) {
            sketch.set(frame.at(right, HIGH, DEEP + 1), Blocks.BLACK_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, frame.front()));
        }
        BlockPos lamp = frame.at(-3, 0, DEEP + 3);
        BlockPos post = Land.ground(level, lamp.getX(), lamp.getZ()).above();
        sketch.set(post, Blocks.DARK_OAK_FENCE);
        sketch.set(post.above(), Blocks.DARK_OAK_FENCE);
        sketch.set(post.above(2), Blocks.LANTERN);
        for (int out = DEEP + 2; out <= DEEP + 6; out++) {
            for (int right = -1; right <= 1; right++) {
                BlockPos at = frame.at(right, 0, out);
                if (Works.mix(at, 4) != 0) {
                    BlockPos ground = Land.ground(level, at.getX(), at.getZ());
                    int beyond = Math.max(0, out - DEEP - 3);
                    sketch.set(at.atY(Mth.clamp(ground.getY(), at.getY() - beyond, at.getY() + beyond)), Blocks.DIRT_PATH);
                }
            }
        }
    }

    private static void woods(ServerLevel level, Frame frame) {
        RandomSource random = RandomSource.create(frame.origin().asLong());
        int planted = 0;
        for (int each = 0; each < TREES * 4 && planted < TREES; each++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double away = WIDE + 7 + random.nextDouble() * (WOODS - WIDE - 7);
            BlockPos near = frame.origin().offset((int) (Math.cos(angle) * away), 0, (int) (Math.sin(angle) * away));
            boolean path = Math.abs(near.subtract(frame.origin()).get(frame.right().getAxis())) < 3 && near.subtract(frame.origin()).get(frame.front().getAxis()) * frame.front().getAxisDirection().getStep() > 0;
            BlockPos foot = Land.ground(level, near.getX(), near.getZ());
            if (path || !level.getBlockState(foot).is(BlockTags.DIRT) || !level.getBlockState(foot.above()).canBeReplaced()) {
                continue;
            }
            blackTree(level, foot.above(), random);
            planted++;
        }
    }

    private static void blackTree(ServerLevel level, BlockPos foot, RandomSource random) {
        int tall = 7 + random.nextInt(5);
        BlockState trunk = Blocks.DARK_OAK_LOG.defaultBlockState();
        for (int up = 0; up < tall; up++) {
            Works.set(level, foot.above(up), trunk);
            if (up > 2 && random.nextInt(2) == 0) {
                Direction way = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                int reach = 1 + random.nextInt(3);
                for (int out = 1; out <= reach; out++) {
                    BlockPos branch = foot.above(up + out / 2).relative(way, out);
                    if (level.getBlockState(branch).canBeReplaced()) {
                        Works.set(level, branch, Blocks.DARK_OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, way.getAxis()));
                    }
                }
            }
        }
        for (Direction way : Direction.Plane.HORIZONTAL) {
            if (random.nextBoolean() && level.getBlockState(foot.relative(way)).canBeReplaced() && !level.getBlockState(foot.relative(way).below()).canBeReplaced()) {
                Works.set(level, foot.relative(way), Blocks.DARK_OAK_WOOD);
            }
        }
    }

    static boolean paid(ItemStack stack) {
        return stack.is(Items.WRITTEN_BOOK) && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PAID);
    }

    private static void book(ServerLevel level, Frame frame) {
        BlockPos at = lectern(frame);
        List<Filterable<Component>> pages = IntStream.rangeClosed(1, 6).mapToObj(page -> Filterable.passThrough((Component) Component.translatable("riders_book.wayfarer." + page))).toList();
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Paid"), "", 0, pages, true));
        CustomData.update(DataComponents.CUSTOM_DATA, book, tag -> tag.putBoolean(PAID, true));
        book.set(DataComponents.CUSTOM_NAME, Component.translatable("riders_book.wayfarer.title").withStyle(style -> style.withItalic(false)));
        LecternBlock.tryPlaceBook(null, level, at, level.getBlockState(at), book);
    }

    private static void people(ServerLevel level, Frame frame) {
        guard(level, feet(level, rounds(frame).getFirst()), frame.front(), 1, Guards.Post.ROUNDS);
        guard(level, feet(level, porch(frame)), frame.front(), 2, Guards.Post.PORCH);
        guard(level, Vec3.atBottomCenterOf(seat(frame)).add(0, 0.5, 0), frame.front(), 1, Guards.Post.TABLE);
        Rider sleeper = guard(level, Vec3.atBottomCenterOf(bed(frame).relative(frame.back())), frame.front(), 2, Guards.Post.BED);
        sleeper.startSleeping(bed(frame).relative(frame.back()));
        Person.Who[] children = {Person.Who.ELDEST, Person.Who.MIDDLE_ONE, Person.Who.YOUNGEST};
        for (int each = 0; each < children.length; each++) {
            Person.Who who = children[each];
            Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(cell(frame).relative(frame.right(), each * 2 - 3).relative(frame.front())), frame.back().toYRot(), child -> {
                child.who(who);
                child.posture(Person.Posture.SITTING);
            });
        }
        for (int each = 0; each < 3; each++) {
            BlockPos beside = frame.at(WIDE + 5, 0, -2 + each * 3);
            BlockPos post = Land.ground(level, beside.getX(), beside.getZ()).above();
            level.setBlockAndUpdate(post, Blocks.DARK_OAK_FENCE.defaultBlockState());
            BlockPos spot = Land.ground(level, post.relative(frame.right(), 2).getX(), post.relative(frame.right(), 2).getZ()).above();
            Works.spawn(level, EntityType.HORSE, Vec3.atBottomCenterOf(spot), frame.left().toYRot(), horse -> {
                horse.setTamed(true);
                horse.equipSaddle(new ItemStack(Items.SADDLE), SoundSource.NEUTRAL);
                horse.setPersistenceRequired();
                horse.addTag(Scenes.THEIR_HORSE);
                horse.setLeashedTo(LeashFenceKnotEntity.getOrCreateKnot(level, post), true);
            });
        }
    }

    static Vec3 feet(ServerLevel level, BlockPos near) {
        return Vec3.atBottomCenterOf(Land.ground(level, near.getX(), near.getZ()).above());
    }

    private static Rider guard(ServerLevel level, Vec3 at, Direction looks, int look, Guards.Post post) {
        return Works.spawn(level, Things.RIDER.get(), at, looks.toYRot(), rider -> {
            rider.arm(look);
            rider.guard();
            rider.addTag(GUARDS);
            rider.addTag(post.tag());
        });
    }
}
