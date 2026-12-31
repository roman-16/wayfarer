package io.github.roman16.wayfarer.jungle;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Comparator;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Clearings {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int ALONE_CHUNKS = 5;
    private static final int BUILT = 64;
    private static final int GRID = 64;
    private static final int HALF = 40;
    private static final int LOOKED_AT = 32;
    private static final int OUTSIDE = 48;
    private static final TagKey<Biome> OVERGROWN = TagKey.create(Registries.BIOME, Wayfarer.id("temple_stands_in"));
    private static final int STEP = 8;
    private static final int WET = 256;

    private static CompletableFuture<Optional<Grounds>> looking;

    private Clearings() {}

    private record Found(Grounds grounds, double worth) {}

    private static void look(ServerLevel level) {
        Land land = new Land(level);
        ChunkGeneratorStructureState places = level.getChunkSource().getGeneratorState();
        RegionClimate.of(level.getChunkSource().randomState()).ifPresent(layout -> looking = CompletableFuture.supplyAsync(() -> Optional.of(best(land, places, layout.at(Layout.Place.JUNGLE))), Util.backgroundExecutor())
                .exceptionally(failed -> {
                    LOGGER.error("the search for the temple's place failed", failed);
                    return Optional.empty();
                }));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Jungle jungle = Jungle.of(server);
        if (jungle.grounds().isPresent() || !Trip.of(server).begun()) {
            return;
        }
        if (looking == null) {
            look(server.overworld());
        } else if (looking.isDone()) {
            looking.join().ifPresent(jungle::settle);
            looking = jungle.grounds().isPresent() ? null : looking;
        }
    }

    static Grounds best(Land land, ChunkGeneratorStructureState places, BlockPos around) {
        long started = System.nanoTime();
        int reach = Balance.get().layout().regionBlocks() * 3 / 4 / GRID;
        List<BlockPos> spots = IntStream.rangeClosed(-reach, reach).boxed().flatMap(dx -> IntStream.rangeClosed(-reach, reach).mapToObj(dz -> around.offset(dx * GRID, 0, dz * GRID))).toList();
        List<Found> rough = spots.parallelStream().map(at -> new Found(new Grounds(at, Direction.SOUTH), glance(land, places, at))).sorted(Comparator.comparingDouble(Found::worth)).limit(LOOKED_AT).toList();
        Found best = rough.parallelStream().map(found -> settle(land, new Found(found.grounds(), found.worth() + worth(land, found.grounds().base())))).min(Comparator.comparingDouble(Found::worth)).orElseThrow();
        LOGGER.info("the temple stands at {} and looks {}, worth {}, the best of {} places, found in {} ms", best.grounds().base().toShortString(), best.grounds().front(), Math.round(best.worth()), spots.size(), (System.nanoTime() - started) / 1_000_000);
        return best.grounds();
    }

    private static double glance(Land land, ChunkGeneratorStructureState places, BlockPos at) {
        int x = at.getX();
        int z = at.getZ();
        IntSummaryStatistics heights = new IntSummaryStatistics();
        int bare = 0;
        int wet = 0;
        for (int dx = -HALF; dx <= HALF; dx += HALF) {
            for (int dz = -HALF; dz <= HALF; dz += HALF) {
                heights.accept(land.surface(x + dx, z + dz));
                bare += land.biome(x + dx, z + dz).is(OVERGROWN) ? 0 : 1;
                wet += land.wet(x + dx, z + dz) ? 1 : 0;
            }
        }
        return (land.biome(x, z).is(OVERGROWN) ? 0 : OUTSIDE) + (bare + wet) * STEP + heights.getMax() - heights.getMin() + (alone(places, at) ? 0 : BUILT);
    }

    private static double worth(Land land, BlockPos at) {
        double wet = land.dry(at.getX(), at.getZ(), HALF) ? 0 : land.dry(at.getX(), at.getZ(), HALF / 2) ? WET / 2.0 : WET;
        return wet + land.spread(at.getX(), at.getZ(), HALF);
    }

    private static Found settle(Land land, Found found) {
        BlockPos at = found.grounds().base();
        int[] heights = IntStream.rangeClosed(-Grounds.EDGE / STEP, Grounds.EDGE / STEP).flatMap(dx -> IntStream.rangeClosed(-Grounds.EDGE / STEP, Grounds.EDGE / STEP).map(dz -> land.surface(at.getX() + dx * STEP, at.getZ() + dz * STEP))).sorted().toArray();
        int base = heights[heights.length / 2];
        record Way(Direction front, double worth) {}
        Way way = Direction.Plane.HORIZONTAL.stream().map(front -> {
            double off = 0;
            for (int out = Grounds.EDGE; out <= Grounds.EDGE + Grounds.PLAZA * 2; out += STEP) {
                BlockPos ahead = at.relative(front, out);
                off += Math.abs(land.surface(ahead.getX(), ahead.getZ()) - base) + (land.wet(ahead.getX(), ahead.getZ()) ? STEP : 0);
            }
            return new Way(front, off / STEP);
        }).min(Comparator.comparingDouble(Way::worth)).orElseThrow();
        return new Found(new Grounds(at.atY(Math.max(base, land.seaLevel())), way.front()), found.worth() + way.worth());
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
