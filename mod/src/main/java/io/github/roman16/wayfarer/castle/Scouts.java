package io.github.roman16.wayfarer.castle;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Scouts {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double WET = 1.5;
    private static final int ALONE_CHUNKS = 7;
    private static final int APART = 192;
    private static final int BUILT = 24;
    private static final int COARSE = 1;
    private static final int FINE = 4;
    private static final int GRID = 64;
    private static final int HOME_BLOCKS = 160;
    private static final int KEPT = 48;
    private static final int OFFERED = 6;

    private static final Deque<BlockPos> others = new ArrayDeque<>();
    private static CompletableFuture<List<BlockPos>> looking;

    private Scouts() {}

    private record Spot(BlockPos at, int middle, int spread, long wet, boolean alone) {
        double worth() {
            return spread + wet * WET + (alone ? 0 : BUILT);
        }
    }

    private static void look(ServerLevel level) {
        Land land = new Land(level);
        ChunkGeneratorStructureState places = level.getChunkSource().getGeneratorState();
        List<BlockPos> homes = Trip.of(level.getServer()).homes(level);
        RegionClimate.of(level.getChunkSource().randomState()).ifPresent(layout -> looking = CompletableFuture.supplyAsync(() -> best(land, places, layout.at(Layout.Place.CASTLE), homes), Util.backgroundExecutor()).exceptionally(failed -> {
            LOGGER.error("the search for the castle's place failed", failed);
            return List.of();
        }));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Castle castle = Castle.of(server);
        Trip trip = Trip.of(server);
        if (castle.place().isPresent() || !trip.begun()) {
            return;
        }
        if (looking == null) {
            look(server.overworld());
        } else if (looking.isDone()) {
            others.addAll(looking.join());
            if (!others.isEmpty()) {
                settle(castle, trip, others.poll());
                looking = null;
            }
        }
    }

    private static void settle(Castle castle, Trip trip, BlockPos middle) {
        castle.settle(new Frame(middle, Direction.getNearest(trip.begin().getX() - middle.getX(), 0, trip.begin().getZ() - middle.getZ())));
    }

    static boolean elsewhere(MinecraftServer server) {
        if (others.isEmpty()) {
            return false;
        }
        settle(Castle.of(server), Trip.of(server), others.poll());
        return true;
    }

    static List<BlockPos> best(Land land, ChunkGeneratorStructureState places, BlockPos around, List<BlockPos> homes) {
        long started = System.nanoTime();
        int reach = Balance.get().layout().regionBlocks() * 3 / 4 / GRID;
        List<Spot> spots = IntStream.rangeClosed(-reach, reach).boxed().flatMap(dx -> IntStream.rangeClosed(-reach, reach).mapToObj(dz -> around.offset(dx * GRID, 0, dz * GRID))).toList().parallelStream()
                .filter(at -> homes.stream().noneMatch(home -> Math.hypot(home.getX() - at.getX(), home.getZ() - at.getZ()) < HOME_BLOCKS)).map(at -> glance(land, places, at, COARSE)).filter(spot -> spot.middle() > land.seaLevel())
                .sorted(Comparator.comparingDouble(Spot::worth)).limit(KEPT).toList();
        List<Spot> sorted = spots.parallelStream().map(spot -> glance(land, places, spot.at(), FINE)).sorted(Comparator.comparingDouble(Spot::worth)).toList();
        List<BlockPos> offered = new ArrayList<>();
        for (Spot spot : sorted) {
            if (offered.size() < OFFERED && offered.stream().allMatch(other -> Math.hypot(other.getX() - spot.at().getX(), other.getZ() - spot.at().getZ()) >= APART)) {
                offered.add(spot.at().atY(spot.middle()));
            }
        }
        LOGGER.info("the castle stands at {}, its ground {} blocks apart, the best of {} places, found in {} ms", offered.isEmpty() ? "no place" : offered.getFirst().toShortString(), sorted.isEmpty() ? 0 : sorted.getFirst().spread(), sorted.size(), (System.nanoTime() - started) / 1_000_000);
        return offered;
    }

    private static Spot glance(Land land, ChunkGeneratorStructureState places, BlockPos at, int steps) {
        List<BlockPos> cells = IntStream.rangeClosed(-steps, steps).boxed().flatMap(dx -> IntStream.rangeClosed(-steps, steps).mapToObj(dz -> at.offset(dx * Hill.WALL / steps, 0, dz * Hill.WALL / steps))).toList();
        int[] heights = cells.stream().mapToInt(cell -> land.surface(cell.getX(), cell.getZ())).sorted().toArray();
        int middle = heights[heights.length * 2 / 3];
        long wet = steps == COARSE ? 0 : cells.stream().filter(cell -> land.wet(cell.getX(), cell.getZ())).count();
        ChunkPos chunk = new ChunkPos(at);
        boolean alone = places.possibleStructureSets().stream().filter(set -> !set.is(Wayfarer.id("town"))).noneMatch(set -> places.hasStructureChunkInRange(set, chunk.x, chunk.z, ALONE_CHUNKS));
        return new Spot(at.atY(middle), middle, heights[heights.length - 1] - heights[0], wet, alone);
    }

    static void forget() {
        looking = null;
        others.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
