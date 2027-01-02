package io.github.roman16.wayfarer.end;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.trip.Holes;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Losses {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int APART_BLOCKS = 256;
    private static final int CHECK_TICKS = 100;
    private static final int DOWN = 18;
    private static final int FARTHEST = 1536;
    private static final int HALF = 16;
    private static final int HOMES_BLOCKS = 192;
    private static final int NEAREST = 320;
    private static final int PLACES_BLOCKS = 256;
    private static final int STEEP = 10;
    private static final int TRIES = 64;
    private static final int UNSEEN_BLOCKS = 224;
    private static final int UP = 26;
    private static CompletableFuture<List<BlockPos>> search;
    private static boolean first;

    private Losses() {}

    static void begins(ServerLevel level, BlockPos fire) {
        first = true;
        looks(level, fire, Balance.get().end().firstHoleBlocks(), Balance.get().end().firstHoleBlocks() * 2);
    }

    private static void looks(ServerLevel level, BlockPos around, int from, int to) {
        Land land = new Land(level);
        long seed = level.random.nextLong();
        search = CompletableFuture.supplyAsync(() -> {
            Random random = new Random(seed);
            return Stream.generate(() -> {
                double angle = random.nextDouble() * Math.PI * 2;
                double out = from + random.nextDouble() * (to - from);
                return around.offset((int) (Math.cos(angle) * out), 0, (int) (Math.sin(angle) * out));
            }).limit(TRIES).filter(at -> land.dry(at.getX(), at.getZ(), HALF) && land.spread(at.getX(), at.getZ(), HALF) <= STEEP).toList();
        }).exceptionally(failed -> {
            LOGGER.error("the search for what goes missing failed: {}", failed.toString());
            return List.of();
        });
    }

    private static boolean clear(ServerLevel level, BlockPos at, boolean near) {
        MinecraftServer server = level.getServer();
        Trip trip = Trip.of(server);
        List<BlockPos> places = Stream.concat(Regions.all(server).stream().flatMap(region -> region.beam().stream()), trip.places().stream()).toList();
        return far(places, at, PLACES_BLOCKS) && far(Ending.of(server).holes(), at, APART_BLOCKS) && far(trip.homes(level), at, near ? Balance.get().end().firstHoleBlocks() / 2 : HOMES_BLOCKS)
                && (near || level.players().stream().noneMatch(player -> player.position().subtract(at.getCenter()).horizontalDistance() < UNSEEN_BLOCKS));
    }

    private static boolean far(List<BlockPos> places, BlockPos at, int blocks) {
        return places.stream().noneMatch(place -> Math.hypot(place.getX() - at.getX(), place.getZ() - at.getZ()) < blocks);
    }

    private static boolean goes(ServerLevel level, BlockPos column) {
        if (!clear(level, column, first)) {
            return false;
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.getChunk((column.getX() >> 4) + dx, (column.getZ() >> 4) + dz);
            }
        }
        BlockPos middle = Land.ground(level, column.getX(), column.getZ());
        if (!Wild.made(level, middle, Balance.get().meadow().radius() + 3, DOWN, UP).isEmpty()) {
            return false;
        }
        Holes.cut(level, middle);
        Ending.of(level.getServer()).hole(middle);
        Holes.show(level.getServer());
        LOGGER.info("a piece of the island is missing at {}", middle.toShortString());
        return true;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Ending ending = Ending.of(server);
        ServerLevel level = server.overworld();
        if (ending.fate() != Ending.Fate.KILLED) {
            return;
        }
        long day = level.getDayTime() / Level.TICKS_PER_DAY;
        if (search != null) {
            if (search.isDone()) {
                boolean gone = search.join().stream().anyMatch(at -> goes(level, at));
                search = null;
                if (gone || !first) {
                    ending.next(day + (gone ? Balance.get().end().holeDays() : 1));
                }
                first = false;
            }
            return;
        }
        if (server.getTickCount() % CHECK_TICKS == 0 && ending.holes().size() < Balance.get().end().holes() && day >= ending.holeOn()) {
            List<ServerPlayer> there = level.players();
            if (!there.isEmpty()) {
                looks(level, there.get(level.random.nextInt(there.size())).blockPosition(), NEAREST, FARTHEST);
            }
        }
    }

    static void forget() {
        first = false;
        search = null;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
