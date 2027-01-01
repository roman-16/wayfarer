package io.github.roman16.wayfarer.snow;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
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
final class Winters {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int ALONE_CHUNKS = 5;
    private static final int BUILT = 64;
    private static final int FAR = 256;
    private static final int GRID = 64;
    private static final int HALF = 40;
    private static final int HIGH_RING = 12;
    private static final int LAKES = 48;
    private static final int NEAR = 128;
    private static final int RING = 88;
    private static final int RIM = 8;
    private static final int WET = 32;

    private static CompletableFuture<Optional<Tarn>> looking;

    private Winters() {}

    private record Spot(BlockPos at, int spread, int ring, boolean wet, boolean alone) {
        double lake() {
            return spread * 2 + (alone ? 0 : BUILT);
        }

        double glen() {
            return spread * 1.5 - Math.clamp(ring, -HIGH_RING, HIGH_RING) + (wet ? WET : 0) + (alone ? 0 : BUILT);
        }

        double away(Spot other) {
            return Math.hypot(at.getX() - other.at.getX(), at.getZ() - other.at.getZ());
        }
    }

    private record Pair(Spot lake, Spot glen) {
        double worth() {
            return lake.lake() + glen.glen();
        }
    }

    private static void look(ServerLevel level) {
        Land land = new Land(level);
        ChunkGeneratorStructureState places = level.getChunkSource().getGeneratorState();
        RegionClimate.of(level.getChunkSource().randomState()).ifPresent(layout -> looking = CompletableFuture.supplyAsync(() -> best(land, places, layout.at(Layout.Place.SNOW)), Util.backgroundExecutor()).exceptionally(failed -> {
            LOGGER.error("the search for the frozen lake's place failed", failed);
            return Optional.empty();
        }));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Snow snow = Snow.of(server);
        if (snow.tarn().isPresent() || !Trip.of(server).begun()) {
            return;
        }
        if (looking == null) {
            look(server.overworld());
        } else if (looking.isDone()) {
            looking.join().ifPresent(tarn -> {
                snow.settle(tarn);
                snow.show(server);
            });
            looking = snow.tarn().isPresent() ? null : looking;
        }
    }

    static Optional<Tarn> best(Land land, ChunkGeneratorStructureState places, BlockPos around) {
        long started = System.nanoTime();
        int reach = Balance.get().layout().regionBlocks() * 3 / 4 / GRID;
        List<Spot> spots = IntStream.rangeClosed(-reach, reach).boxed().flatMap(dx -> IntStream.rangeClosed(-reach, reach).mapToObj(dz -> around.offset(dx * GRID, 0, dz * GRID))).toList().parallelStream()
                .map(at -> glance(land, places, at)).filter(spot -> spot.at().getY() > land.seaLevel()).toList();
        List<Spot> lakes = spots.stream().sorted(Comparator.comparingDouble(Spot::lake)).limit(LAKES).toList();
        Optional<Tarn> best = lakes.stream().flatMap(lake -> spots.stream().filter(glen -> glen.away(lake) >= NEAR && glen.away(lake) <= FAR).map(glen -> new Pair(lake, glen))).min(Comparator.comparingDouble(Pair::worth))
                .map(pair -> new Tarn(rim(land, pair.lake().at()), pair.glen().at()));
        LOGGER.info("the frozen lake lies at {}, the valley at {}, the best of {} places, found in {} ms", best.map(tarn -> tarn.lake().toShortString()).orElse("no place"), best.map(tarn -> tarn.glen().toShortString()).orElse("no place"), spots.size(),
                (System.nanoTime() - started) / 1_000_000);
        return best;
    }

    private static Spot glance(Land land, ChunkGeneratorStructureState places, BlockPos at) {
        int[] heights = IntStream.range(0, 9).map(each -> land.surface(at.getX() + (each % 3 - 1) * HALF, at.getZ() + (each / 3 - 1) * HALF)).sorted().toArray();
        int middle = heights[heights.length / 2];
        double ring = IntStream.range(0, 8).map(each -> land.surface(at.getX() + (int) (Math.cos(each * Math.PI / 4) * RING), at.getZ() + (int) (Math.sin(each * Math.PI / 4) * RING))).average().orElse(middle);
        return new Spot(at.atY(middle), heights[heights.length - 1] - heights[0], (int) ring - middle, land.wet(at.getX(), at.getZ()), alone(places, at));
    }

    private static BlockPos rim(Land land, BlockPos lake) {
        int[] heights = IntStream.range(0, RIM * 2).map(each -> land.surface(lake.getX() + (int) (Math.cos(each * Math.PI / RIM) * Tarn.RADIUS), lake.getZ() + (int) (Math.sin(each * Math.PI / RIM) * Tarn.RADIUS))).sorted().toArray();
        return lake.atY(Math.max(land.seaLevel(), heights[RIM / 2]));
    }

    private static boolean alone(ChunkGeneratorStructureState places, BlockPos at) {
        ChunkPos chunk = new ChunkPos(at);
        return places.possibleStructureSets().stream().filter(set -> !set.is(Wayfarer.id("town"))).noneMatch(set -> places.hasStructureChunkInRange(set, chunk.x, chunk.z, ALONE_CHUNKS));
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        looking = null;
    }
}
