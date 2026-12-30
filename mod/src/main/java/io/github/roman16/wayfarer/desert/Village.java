package io.github.roman16.wayfarer.desert;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Village {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_village", Comparator.comparingLong(ChunkPos::toLong), 200);
    private static final BlockState BRICK = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    private static final BlockState TRIM = Blocks.CUT_SANDSTONE.defaultBlockState();
    private static final double DIAGONAL = 1.3;
    private static final int CHECK_TICKS = 20;
    private static final int FAR = 34;
    private static final int FIRE_BACK = 10;
    private static final int FIRE_FROM = 20;
    private static final int FIRE_HALF = 7;
    private static final int FIRE_TO = 32;
    private static final int HELD_CHUNKS = 4;
    private static final int LOADED_BLOCKS = 40;
    private static final int NEAR = 14;
    private static final int PLOT_HALF = 6;
    private static final int SCENE_BLOCKS = 48;
    private static final int SIDES = 24;
    private static final int SPRING_AHEAD = 13;
    private static final int STAGES = 4;
    private static final int UNSEEN_BLOCKS = 96;
    private static final int WORM_HALF = 5;

    private Village() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Desert desert = Desert.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || desert.bed().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Desert.Bed bed = desert.bed().get();
        if (desert.village() == 0) {
            found(level, desert, bed);
            return;
        }
        BlockPos fire = desert.camp().orElseThrow();
        if (level.getNearestPlayer(fire.getX(), fire.getY(), fire.getZ(), SCENE_BLOCKS, false) != null) {
            Camp.singer(level, fire, Person.Who.OLD_SINGER).ifPresent(old -> Singers.wake(level, desert, old));
        }
        long day = level.getDayTime() / Level.TICKS_PER_DAY;
        boolean unseen = level.players().stream().noneMatch(player -> Math.hypot(player.getX() - fire.getX(), player.getZ() - fire.getZ()) < UNSEEN_BLOCKS);
        if (desert.village() < STAGES && day > desert.villageDay() && unseen && !level.players().isEmpty() && ready(level, fire) && grow(level, desert, fire, desert.village() + 1)) {
            desert.grow(day);
            LOGGER.info("the Singers' village grows to {} at {}", desert.village(), fire.toShortString());
        }
    }

    private static boolean ready(ServerLevel level, BlockPos at) {
        ChunkPos chunk = new ChunkPos(at);
        level.getChunkSource().addRegionTicket(TICKET, chunk, HELD_CHUNKS, chunk);
        return Land.loaded(level, at, LOADED_BLOCKS);
    }

    static void found(ServerLevel level, Desert desert, Desert.Bed bed) {
        if (!ready(level, bed.at())) {
            return;
        }
        desert.camp().filter(at -> ready(level, at)).ifPresent(at -> Camp.leave(level, at));
        Direction way = Direction.fromYRot(bed.yaw());
        BlockPos fire = plot(level, desert, bed, bed.at().relative(way.getOpposite(), FIRE_BACK), FIRE_HALF, FIRE_FROM, FIRE_TO);
        desert.plot(fire);
        Vec3 worm = nearest(bed, fire);
        Direction away = Direction.getNearest(fire.getX() - worm.x, 0, fire.getZ() - worm.z);
        Pitch pitch = Pitch.lie(level);
        pitch.fire(fire);
        pitch.round(fire.relative(away, 5), away, 0);
        pitch.ridge(fire.relative(away.getClockWise(), 6), away.getClockWise(), 1);
        pitch.raise();
        BlockPos at = Land.ground(level, fire.getX(), fire.getZ()).above();
        desert.camp(level.getBlockState(at.below()).is(Blocks.CAMPFIRE) ? at.below() : at);
        Camp.settle(level, fire, List.of(Person.Who.OLD_SINGER, Person.Who.SINGER, Person.Who.DRUMMER, Person.Who.GIRL));
        BlockPos beside = Land.ground(level, fire.getX() + 4, fire.getZ() + 3).above();
        Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(beside), Direction.WEST.toYRot(), father -> father.who(Person.Who.FATHER));
        BlockPos ahead = bed.at().relative(way, SPRING_AHEAD);
        if (built(level, ahead, PLOT_HALF) == 0) {
            spring(level, ahead, 2);
        }
        desert.grow(level.getDayTime() / Level.TICKS_PER_DAY);
    }

    private static Vec3 nearest(Desert.Bed bed, BlockPos to) {
        Vec3 head = Vec3.atBottomCenterOf(bed.at());
        return IntStream.rangeClosed(-4, SandWorm.LENGTH).mapToObj(along -> SandWorm.lying(head, bed.yaw(), along)).min(Comparator.comparingDouble(at -> Math.hypot(at.x - to.getX(), at.z - to.getZ()))).orElse(head);
    }

    static BlockPos plot(ServerLevel level, Desert desert, Desert.Bed bed, BlockPos around, int half, int from, int to) {
        BlockPos middle = desert.middle().orElseThrow();
        BlockPos best = around.offset(to, 0, 0);
        double least = Double.MAX_VALUE;
        for (int out = from; out <= to; out += 4) {
            for (int side = 0; side < SIDES; side++) {
                double angle = Math.PI * 2 * side / SIDES;
                BlockPos at = around.offset((int) Math.round(Math.cos(angle) * out), 0, (int) Math.round(Math.sin(angle) * out));
                Vec3 worm = nearest(bed, at);
                double free = Math.hypot(worm.x - at.getX(), worm.z - at.getZ()) - half * DIAGONAL - WORM_HALF;
                double worth = rough(level, at, half) * 4 + built(level, at, half) * 32 + out / 8.0 + (free < 0 ? 64 - free : 0) + Rocks.near(middle, at.getX(), at.getZ(), half + 7).stream().filter(rock -> rock.kind() != Rocks.Kind.CRATER).count() * 32
                        + desert.plots().stream().filter(taken -> Math.max(Math.abs(taken.getX() - at.getX()), Math.abs(taken.getZ() - at.getZ())) < half + PLOT_HALF).count() * 128;
                if (worth < least) {
                    least = worth;
                    best = at;
                }
            }
        }
        return best;
    }

    private static int built(ServerLevel level, BlockPos at, int half) {
        return (int) BlockPos.betweenClosedStream(at.offset(-half, 0, -half), at.offset(half, 0, half))
                .filter(column -> Ground.built(level, column.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) - 1))).count();
    }

    private static int rough(ServerLevel level, BlockPos at, int half) {
        int least = Integer.MAX_VALUE;
        int most = Integer.MIN_VALUE;
        int wet = 0;
        for (int dx = -half; dx <= half; dx += half) {
            for (int dz = -half; dz <= half; dz += half) {
                BlockPos ground = Land.ground(level, at.getX() + dx, at.getZ() + dz);
                least = Math.min(least, ground.getY());
                most = Math.max(most, ground.getY());
                wet += level.getFluidState(ground).isEmpty() && level.getFluidState(ground.above()).isEmpty() ? 0 : 8;
            }
        }
        return most - least + wet;
    }

    private static void spring(ServerLevel level, BlockPos at, int radius) {
        Ground.crater(level, at.getX(), at.getZ(), radius + 4, false);
        water(level, at, radius);
    }

    static void water(ServerLevel level, BlockPos middle, int radius) {
        BlockPos bottom = Ground.top(level, middle.getX(), middle.getZ());
        for (BlockPos at : BlockPos.betweenClosed(bottom.offset(-radius - 2, 0, -radius - 2), bottom.offset(radius + 2, 0, radius + 2))) {
            double out = Math.hypot(at.getX() - bottom.getX(), at.getZ() - bottom.getZ());
            BlockPos top = Ground.top(level, at.getX(), at.getZ());
            if (out <= radius + 0.4) {
                for (int y = bottom.getY() + 1; y <= top.getY(); y++) {
                    level.setBlock(at.atY(y), Blocks.AIR.defaultBlockState(), Works.FLAGS);
                }
                level.setBlock(at.below(), Blocks.CLAY.defaultBlockState(), Works.FLAGS);
                level.setBlock(at, Blocks.WATER.defaultBlockState(), Works.FLAGS);
            } else if (out <= radius + 1.6 && top.getY() <= bottom.getY() + 1) {
                level.setBlock(at.atY(Math.max(top.getY(), bottom.getY())), Blocks.GRASS_BLOCK.defaultBlockState(), Works.FLAGS);
                if (Works.mix(at, 3) == 0) {
                    level.setBlock(at.atY(Math.max(top.getY(), bottom.getY()) + 1), (Works.mix(at, 2) == 0 ? Blocks.SHORT_GRASS : Blocks.FERN).defaultBlockState(), Works.FLAGS);
                }
            }
        }
    }

    static boolean grow(ServerLevel level, Desert desert, BlockPos fire, int stage) {
        return switch (stage) {
            case 2 -> claim(level, desert, fire, 4).map(at -> {
                garden(level, at.offset(-3, 0, -2));
                for (int each = 0; each < 3; each++) {
                    int radius = 1 + each % 2;
                    claim(level, desert, fire, 3).ifPresent(spot -> spring(level, spot, radius));
                }
                return at;
            }).isPresent();
            case 3 -> claim(level, desert, fire, 5).map(at -> {
                house(level, at.offset(-3, 0, -3), false);
                return at;
            }).isPresent();
            case 4 -> {
                BlockPos begun = desert.plots().getLast();
                yield claim(level, desert, fire, 5).map(at -> {
                    house(level, begun.offset(-3, 0, -3), true);
                    house(level, at.offset(-3, 0, -3), true);
                    for (int each = 0; each < 3; each++) {
                        claim(level, desert, fire, 2).ifPresent(spot -> palm(level, spot));
                    }
                    return at;
                }).isPresent();
            }
            default -> false;
        };
    }

    private static Optional<BlockPos> claim(ServerLevel level, Desert desert, BlockPos fire, int half) {
        Optional<BlockPos> free = Optional.of(plot(level, desert, desert.bed().orElseThrow(), fire, half, NEAR, FAR)).filter(at -> built(level, at, half) == 0);
        free.ifPresent(desert::plot);
        return free;
    }

    private static void garden(ServerLevel level, BlockPos near) {
        int y = Land.ground(level, near.getX(), near.getZ()).getY();
        for (int dx = 0; dx < 7; dx++) {
            for (int dz = 0; dz < 5; dz++) {
                BlockPos at = near.offset(dx, 0, dz).atY(y);
                boolean rim = dx == 0 || dx == 6 || dz == 0 || dz == 4;
                level.setBlock(at.below(), BRICK, Works.FLAGS);
                Works.foot(level, at.below(), BRICK);
                for (int up = 1; up < 4; up++) {
                    level.setBlock(at.above(up), Blocks.AIR.defaultBlockState(), Works.FLAGS);
                }
                level.setBlock(at, rim ? Blocks.STRIPPED_ACACIA_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, dz == 0 || dz == 4 ? Direction.Axis.X : Direction.Axis.Z)
                        : dz == 2 ? Blocks.WATER.defaultBlockState() : Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), Works.FLAGS);
                if (!rim && dz != 2) {
                    level.setBlock(at.above(), (dz == 1 ? Blocks.WHEAT : Blocks.CARROTS).defaultBlockState().setValue(CropBlock.AGE, 2 + Works.mix(at, 4)), Works.FLAGS);
                }
            }
        }
    }

    private static void house(ServerLevel level, BlockPos near, boolean whole) {
        int y = Land.ground(level, near.getX() + 3, near.getZ() + 2).getY();
        for (int dx = 0; dx < 7; dx++) {
            for (int dz = 0; dz < 6; dz++) {
                BlockPos at = near.offset(dx, 0, dz).atY(y);
                boolean wall = dx == 0 || dx == 6 || dz == 0 || dz == 5;
                boolean corner = (dx == 0 || dx == 6) && (dz == 0 || dz == 5);
                level.setBlock(at, wall ? TRIM : Blocks.ORANGE_TERRACOTTA.defaultBlockState(), Works.FLAGS);
                Works.foot(level, at, BRICK);
                for (int up = 1; up <= 5; up++) {
                    boolean door = dx == 3 && dz == 5 && up < 3;
                    boolean window = up == 2 && (dx == 1 || dx == 5) && dz == 5 || up == 2 && dz == 3 && (dx == 0 || dx == 6);
                    boolean built = whole || up < 2 + Works.mix(at, 3) || corner && up < 4;
                    BlockState state = Blocks.AIR.defaultBlockState();
                    if (wall && up < 4 && !door && !window && built) {
                        state = corner ? TRIM : BRICK;
                    } else if (whole && up == 4) {
                        state = wall ? Blocks.CUT_SANDSTONE.defaultBlockState() : BRICK;
                    } else if (whole && up == 5 && wall && (dx + dz) % 2 == 0) {
                        state = Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState();
                    }
                    level.setBlock(at.above(up), state, Works.FLAGS);
                }
            }
        }
        BlockPos front = near.offset(0, 0, 6).atY(y);
        if (!whole) {
            for (int each = 0; each < 3; each++) {
                BlockPos at = Land.ground(level, front.getX() + each, front.getZ() + 1).above();
                level.setBlock(at, each == 1 ? Blocks.CRAFTING_TABLE.defaultBlockState() : BRICK, Works.FLAGS);
            }
            return;
        }
        BlockPos in = near.atY(y + 1);
        level.setBlock(in.offset(5, 0, 1), Blocks.CYAN_CARPET.defaultBlockState(), Works.FLAGS);
        level.setBlock(in.offset(4, 0, 1), Blocks.CYAN_CARPET.defaultBlockState(), Works.FLAGS);
        level.setBlock(in.offset(1, 0, 1), Blocks.BARREL.defaultBlockState(), Works.FLAGS);
        level.setBlock(in.offset(2, 0, 1), Blocks.CRAFTING_TABLE.defaultBlockState(), Works.FLAGS);
        level.setBlock(in.offset(3, 2, 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), Works.FLAGS);
        for (int dx = 1; dx < 6; dx++) {
            level.setBlock(front.offset(dx, 4, 0), (dx % 2 == 0 ? Blocks.CYAN_WOOL : Blocks.WHITE_WOOL).defaultBlockState(), Works.FLAGS);
        }
        for (int dx : new int[] {1, 5}) {
            BlockPos post = front.offset(dx, 3, 0);
            while (level.getBlockState(post).canBeReplaced() && post.getY() > y - 4) {
                level.setBlock(post, Blocks.ACACIA_FENCE.defaultBlockState(), Works.FLAGS);
                post = post.below();
            }
        }
    }

    private static void palm(ServerLevel level, BlockPos near) {
        BlockPos foot = Land.ground(level, near.getX(), near.getZ()).above();
        int high = 6 + Works.mix(foot, 3);
        for (int up = 0; up < high; up++) {
            level.setBlock(foot.above(up), Blocks.JUNGLE_LOG.defaultBlockState(), Works.FLAGS);
        }
        BlockState leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        level.setBlock(foot.above(high), leaves, Works.FLAGS);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int out = 1; out <= 3; out++) {
                level.setBlock(foot.above(high - (out == 3 ? 1 : 0)).relative(side, out), leaves, Works.FLAGS);
            }
            level.setBlock(foot.above(high).relative(side).relative(side.getClockWise()), leaves, Works.FLAGS);
        }
    }
}
