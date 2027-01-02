package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.NearDragon;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Vigil {
    static final int COMES = 12300;
    static final int ENDS = 14200;
    static final int SHUTS = 12000;
    private static final double CIRCLES = 3;
    private static final int ABOVE = 72;
    private static final int CHEERS = 6;
    private static final int LATEST = 12800;
    private static final int SEEN_BLOCKS = 256;
    private static final int SHUTTERS_A_TICK = 4;
    private static final int TICKS = 5;

    private static long flewOn = -1;
    private static boolean closes;
    private static NearDragon dragon;
    private static int moved;
    private static Optional<Boolean> shut = Optional.empty();

    private Vigil() {}

    public static boolean silent(MinecraftServer server) {
        long time = Rounds.time(server.overworld());
        return dragon != null && !Truth.of(server).known() && time >= SHUTS && time < ENDS && Castle.of(server).lived().isPresent();
    }

    static double circled() {
        return dragon == null ? 0 : dragon.rounds();
    }

    static boolean flies() {
        return dragon != null;
    }

    private static boolean watched(ServerLevel level, Frame town, int blocks) {
        return level.players().stream().anyMatch(player -> player.position().closerThan(Vec3.atCenterOf(town.origin()), blocks));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Castle castle = Castle.of(server);
        if (castle.standing().isEmpty()) {
            return;
        }
        Frame town = castle.standing().get();
        if (dragon != null) {
            circles(level, town);
        } else if (castle.lived().isPresent() && Ending.of(server).fate() != Ending.Fate.KILLED) {
            long time = Rounds.time(level);
            long day = level.getDayTime() / Level.TICKS_PER_DAY;
            if (time >= COMES && time < LATEST && flewOn != day && watched(level, town, SEEN_BLOCKS)) {
                flewOn = day;
                dragon = NearDragon.comes(level, Vec3.atCenterOf(town.origin().above(ABOVE)), Vec3.directionFromRotation(0, level.random.nextFloat() * 360), () -> {});
                dragon.roar(0.7f);
            }
        }
        if (server.getTickCount() % TICKS == 0 && Land.loaded(level, town.origin(), Hill.WALL)) {
            long time = Rounds.time(level);
            shutters(level, town, castle.lived().isPresent() && time >= SHUTS && time < ENDS && (dragon != null || time < LATEST));
        }
    }

    private static void circles(ServerLevel level, Frame town) {
        if (dragon.isRemoved()) {
            dragon = null;
            return;
        }
        dragon.awake(level);
        if (dragon.act() == NearDragon.Act.CIRCLES && (circled() >= CIRCLES || !watched(level, town, SEEN_BLOCKS * 2))) {
            dragon.leave();
            cheer(level, town);
        }
    }

    private static void cheer(ServerLevel level, Frame town) {
        List<BlockPos> spots = Stream.concat(Market.stalls(town).stream().map(Market.Stall::before), Stream.of(town.at(0, Hill.PLAZA + 1, 20), town.at(0, 18, 42))).toList();
        for (int each = 0; each < CHEERS; each++) {
            BlockPos at = spots.get(level.random.nextInt(spots.size()));
            level.playSound(null, at, each % 2 == 0 ? SoundEvents.VILLAGER_CELEBRATE : SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 3, 0.8f + level.random.nextFloat() * 0.4f);
        }
    }

    private static void shutters(ServerLevel level, Frame town, boolean close) {
        if (shut.filter(now -> now == close).isPresent()) {
            return;
        }
        if (closes != close) {
            closes = close;
            moved = 0;
        }
        List<House> houses = House.all();
        for (int each = 0; each < SHUTTERS_A_TICK && moved < houses.size(); each++, moved++) {
            House house = houses.get(moved);
            boolean changed = false;
            for (BlockPos at : house.shutters(town)) {
                boolean there = level.getBlockState(at).is(Blocks.SPRUCE_TRAPDOOR);
                if (close && level.isEmptyBlock(at) || !close && there) {
                    Works.set(level, at, close ? Houses.shutter(house, town) : Blocks.AIR.defaultBlockState());
                    changed = true;
                }
            }
            if (changed) {
                level.playSound(null, house.step(town), close ? SoundEvents.WOODEN_TRAPDOOR_CLOSE : SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7f, 0.8f + level.random.nextFloat() * 0.3f);
            }
        }
        if (moved >= houses.size()) {
            moved = 0;
            shut = Optional.of(close);
        }
    }

    static void forget() {
        if (dragon != null) {
            dragon.discard();
        }
        closes = false;
        dragon = null;
        flewOn = -1;
        moved = 0;
        shut = Optional.empty();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
