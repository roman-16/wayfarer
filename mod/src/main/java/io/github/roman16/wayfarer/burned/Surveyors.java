package io.github.roman16.wayfarer.burned;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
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
final class Surveyors {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double WET = 2;
    private static final int ALONE_CHUNKS = 6;
    private static final int BUILT = 24;
    private static final int COARSE = 1;
    private static final int FINE = 4;
    private static final int GRID = 64;
    private static final int HALF = 88;
    private static final int KEPT = 32;

    private static CompletableFuture<Optional<BlockPos>> looking;

    private Surveyors() {}

    private record Spot(BlockPos at, int middle, int spread, long wet, boolean alone) {
        double worth() {
            return spread + wet * WET + (alone ? 0 : BUILT);
        }
    }

    private static void look(ServerLevel level) {
        Land land = new Land(level);
        ChunkGeneratorStructureState places = level.getChunkSource().getGeneratorState();
        RegionClimate.of(level.getChunkSource().randomState()).ifPresent(layout -> looking = CompletableFuture.supplyAsync(() -> best(land, places, layout.at(Layout.Place.BURNED_TOWN)), Util.backgroundExecutor()).exceptionally(failed -> {
            LOGGER.error("the search for the burned town's place failed", failed);
            return Optional.empty();
        }));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        BurnedTown town = BurnedTown.of(server);
        Trip trip = Trip.of(server);
        if (town.place().isPresent() || !trip.begun()) {
            return;
        }
        if (looking == null) {
            look(server.overworld());
        } else if (looking.isDone()) {
            looking.join().ifPresent(middle -> town.settle(new Frame(middle, towards(middle, trip.begin()))));
            looking = town.place().isPresent() ? null : looking;
        }
    }

    private static Direction towards(BlockPos from, BlockPos to) {
        return Direction.getNearest(to.getX() - from.getX(), 0, to.getZ() - from.getZ());
    }

    static Optional<BlockPos> best(Land land, ChunkGeneratorStructureState places, BlockPos around) {
        long started = System.nanoTime();
        int reach = Balance.get().layout().regionBlocks() * 3 / 4 / GRID;
        List<Spot> spots = IntStream.rangeClosed(-reach, reach).boxed().flatMap(dx -> IntStream.rangeClosed(-reach, reach).mapToObj(dz -> around.offset(dx * GRID, 0, dz * GRID))).toList().parallelStream()
                .map(at -> glance(land, places, at, COARSE)).filter(spot -> spot.middle() > land.seaLevel()).sorted(Comparator.comparingDouble(Spot::worth)).limit(KEPT).toList();
        Optional<Spot> best = spots.parallelStream().map(spot -> glance(land, places, spot.at(), FINE)).min(Comparator.comparingDouble(Spot::worth));
        LOGGER.info("the burned town lies at {}, its ground {} blocks apart, found in {} ms", best.map(spot -> spot.at().toShortString()).orElse("no place"), best.map(Spot::spread).orElse(0), (System.nanoTime() - started) / 1_000_000);
        return best.map(spot -> spot.at().atY(spot.middle()));
    }

    private static Spot glance(Land land, ChunkGeneratorStructureState places, BlockPos at, int steps) {
        List<BlockPos> cells = IntStream.rangeClosed(-steps, steps).boxed().flatMap(dx -> IntStream.rangeClosed(-steps, steps).mapToObj(dz -> at.offset(dx * HALF / steps, 0, dz * HALF / steps))).toList();
        int[] heights = cells.stream().mapToInt(cell -> land.surface(cell.getX(), cell.getZ())).sorted().toArray();
        int middle = heights[heights.length / 2];
        long wet = steps == COARSE ? 0 : cells.stream().filter(cell -> land.wet(cell.getX(), cell.getZ())).count();
        return new Spot(at.atY(middle), middle, heights[heights.length - 1] - heights[0], wet, alone(places, at));
    }

    private static boolean alone(ChunkGeneratorStructureState places, BlockPos at) {
        ChunkPos chunk = new ChunkPos(at);
        return places.possibleStructureSets().stream().filter(set -> !set.is(Wayfarer.id("town"))).noneMatch(set -> places.hasStructureChunkInRange(set, chunk.x, chunk.z, ALONE_CHUNKS));
    }

    static void forget() {
        looking = null;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
