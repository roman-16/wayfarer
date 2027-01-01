package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Nest {
    static final String FOUND = "nest";
    static final String MARKS = "nest.marks";
    private static final String BOWL = "nest.bowl";
    private static final double CLIMB = 0.42;
    private static final double LEDGE = 3.1;
    private static final double SEEN_BLOCKS = 6;
    private static final int CHECK_TICKS = 10;
    private static final int FOOT = 15;
    private static final int HIGH = 30;
    private static final int MARK_COUNT = 7;
    private static final int TOP = 10;
    private static final int UNDER = 7;
    private static final int WALL_DEEP = 3;
    private static final int WALL_HIGH = 8;

    private Nest() {}

    static Frame frame(Trip.Station station) {
        return new Frame(station.at(), station.facing().getOpposite());
    }

    static BlockPos open(Trip.Station station) {
        return frame(station).at(1, HIGH + 1, 0);
    }

    static Vec3 marks(Trip.Station station) {
        return Vec3.atCenterOf(frame(station).at(0, HIGH + 4, 2 - TOP));
    }

    private static Block rock(BlockPos at, double up) {
        int mix = Works.mix(at, 9);
        double band = Math.sin(at.getY() * 0.55 + at.getX() * 0.13 + at.getZ() * 0.09);
        if (up < 0.25 && mix < 3) {
            return Blocks.MOSSY_COBBLESTONE;
        }
        return band > 0.72 ? Blocks.ANDESITE : band < -0.78 ? Blocks.TUFF : mix == 0 ? Blocks.COBBLESTONE : Blocks.STONE;
    }

    private static double radius(double angle, double up) {
        double share = up / HIGH;
        double wide = FOOT - (FOOT - TOP) * Math.pow(share, 0.6);
        return wide + Math.sin(angle * 3 + up * 0.14) * 1.1 + Math.sin(angle * 5 - up * 0.55) * 0.5 + Math.sin(up * 0.8 + angle * 2) * 0.6;
    }

    private static double path(double angle) {
        return Math.floorMod((int) Math.round(Math.toDegrees(angle) * 16), 360 * 16) / 16.0;
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Frame frame = new Frame(base, station.facing().getOpposite());
        Works.clear(level, base.above(), FOOT + 5, HIGH);
        for (int right = -FOOT - 3; right <= FOOT + 3; right++) {
            for (int out = -FOOT - 3; out <= FOOT + 3; out++) {
                double away = Math.hypot(right, out);
                double angle = Math.atan2(out, right);
                BlockPos column = frame.at(right, 0, out);
                int ground = Land.ground(level, column.getX(), column.getZ()).getY() - base.getY();
                for (int up = Math.min(ground, 0) - 1; up <= HIGH; up++) {
                    if (away > radius(angle, Math.max(0, up)) || up > ground && ledge(away, angle, up)) {
                        continue;
                    }
                    BlockPos at = frame.at(right, up, out);
                    boolean bare = up == HIGH || up < HIGH && (away > radius(angle, up + 1) || ledge(away, angle, up + 1));
                    Works.set(level, at, bare && Works.mix(at, 3) != 0 && up < HIGH - 1 ? (Works.mix(at, 5) == 0 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK) : rock(at, up / (double) HIGH));
                    if (bare && up < HIGH - 1 && Works.mix(at.above(), 7) == 0) {
                        Works.set(level, at.above(), Works.mix(at, 2) == 0 ? Blocks.SHORT_GRASS : Blocks.FERN);
                    }
                }
            }
        }
        back(level, frame);
        nest(level, frame);
        return base;
    }

    private static boolean ledge(double away, double angle, int up) {
        double turned = path(angle - Math.PI / 2);
        for (int turn = 0; turn < 4; turn++) {
            double floor = (Math.toRadians(turned) + turn * Math.PI * 2) * (FOOT + TOP) / 2 * CLIMB;
            if (floor > HIGH) {
                break;
            }
            if (up > floor && up <= floor + 4 && away > radius(angle, up) - LEDGE) {
                return true;
            }
        }
        return false;
    }

    private static void back(ServerLevel level, Frame frame) {
        for (int right = -6; right <= 6; right++) {
            int stands = WALL_HIGH - Math.abs(right) / 2 - Works.mix(frame.at(right, 1, 0), 2);
            for (int deep = 0; deep < WALL_DEEP; deep++) {
                int lower = stands - deep * 2 + Works.mix(frame.at(right, 2, deep), 2);
                for (int up = -UNDER + deep * 3; up <= lower; up++) {
                    BlockPos at = frame.at(right, HIGH + up, 1 - TOP - deep);
                    if (up > 0 || Works.hollow(level.getBlockState(at))) {
                        Works.set(level, at, rock(at, 1));
                    }
                }
            }
        }
        for (int mark = 0; mark < MARK_COUNT; mark++) {
            Works.set(level, frame.at(mark % 3 - 1, HIGH + 1 + mark, 1 - TOP), Things.HEIGHT_MARK.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()));
        }
    }

    private static void nest(ServerLevel level, Frame frame) {
        for (int right = -5; right <= 5; right++) {
            for (int out = -5; out <= 4; out++) {
                double away = Math.hypot(right, out);
                BlockPos at = frame.at(right, HIGH + 1, out);
                if (away > 5.4) {
                    continue;
                }
                Direction.Axis along = Math.abs(right) > Math.abs(out) ? frame.front().getAxis() : frame.right().getAxis();
                if (away > 3.4) {
                    boolean gap = out > 2 && Math.abs(right) < 2;
                    if (!gap) {
                        Works.set(level, at, twig(at, along));
                        if (away > 3.9 && Works.mix(at, 3) != 0) {
                            Works.set(level, at.above(), twig(at.above(), along));
                        }
                    }
                } else {
                    Works.set(level, at.below(), Works.mix(at, 3) == 0 ? Blocks.HAY_BLOCK : Works.mix(at, 3) == 1 ? Blocks.COARSE_DIRT : Blocks.MOSS_BLOCK);
                }
            }
        }
        for (int[] egg : new int[][] {{-1, 0}, {0, -2}, {-2, -2}, {1, 2}}) {
            Works.set(level, frame.at(egg[0], HIGH + 1, egg[1]), Things.OLD_EGG.get());
        }
        Works.set(level, frame.at(1, HIGH + 1, 0), Things.OPEN_EGG.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()));
    }

    private static BlockState twig(BlockPos at, Direction.Axis along) {
        return switch (Works.mix(at, 5)) {
            case 0 -> Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along);
            case 1 -> Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along);
            case 2 -> Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            case 3 -> Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along);
            default -> Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along);
        };
    }

    public static void reaches(ServerPlayer player, BlockPos at) {
        Trip trip = Trip.of(player.server);
        if (trip.said(BOWL)) {
            player.displayClientMessage(Component.translatable("nest.wayfarer.empty"), true);
            return;
        }
        trip.say(BOWL);
        ItemStack bowl = new ItemStack(Things.SHELL_BOWL.get());
        if (!player.getInventory().add(bowl)) {
            player.drop(bowl, false);
        }
        player.serverLevel().playSound(null, at, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 0.8f);
        Talks.start(Talk.at(player.serverLevel(), at, SEEN_BLOCKS * 2).say(Voice.NARRATOR, "nest.wayfarer.bowl"));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        Optional<Trip.Station> nest = trip.station(Trip.Kind.NEST).filter(Trip.Station::raised);
        if (server.getTickCount() % CHECK_TICKS != 0 || nest.isEmpty() || trip.said(FOUND) && trip.said(MARKS)) {
            return;
        }
        ServerLevel level = server.overworld();
        Vec3 eggs = Vec3.atCenterOf(open(nest.get()));
        level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(eggs, SEEN_BLOCKS + 2) && !Talks.hears(player)).stream().findFirst().ifPresent(player -> {
            if (!trip.said(FOUND) && player.position().closerThan(eggs, SEEN_BLOCKS)) {
                trip.say(FOUND);
                Talk talk = Talk.everywhere(Voice.WAYFARER, server).say(Voice.NARRATOR, "nest.wayfarer.eggs").say(Voice.NARRATOR, "nest.wayfarer.open");
                talk.say(Voice.WAYFARER, "nest.wayfarer.voice");
                if (Truth.of(server).known()) {
                    talk.say(Voice.WAYFARER, "nest.wayfarer.wind");
                }
                Talks.start(talk);
            } else if (trip.said(FOUND) && !trip.said(MARKS) && Ruin.looks(player, marks(nest.get()))) {
                trip.say(MARKS);
                Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.NARRATOR, "nest.wayfarer.marks").say(Voice.NARRATOR, "nest.wayfarer.last").say(Voice.WAYFARER, "nest.wayfarer.tall"));
            }
        });
    }
}
