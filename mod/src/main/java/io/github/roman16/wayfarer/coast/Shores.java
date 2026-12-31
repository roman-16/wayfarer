package io.github.roman16.wayfarer.coast;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Shores {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double GENTLE = 0.6;
    private static final double SPREAD_COUNTS = 0.25;
    private static final int ALONE_CHUNKS = 5;
    private static final int CLIFF_FAR = 112;
    private static final int CLIFF_HALF = 24;
    private static final int CLIFF_HIGH = 80;
    private static final int CLIFF_LOW = 68;
    private static final int CLIFF_NEAR = 56;
    private static final int DEEP = 16;
    private static final int DEEPEST = 18;
    private static final int GRID = 96;
    private static final int LAND_NEAR = 88;
    private static final int LOOKED_AT = 24;
    private static final int ROCKY = 16;
    private static final int SHALLOWEST = 12;
    private static final int SHORE = 48;
    private static final int SIDES = 16;
    private static final int STEP = 8;
    private static final int TAKEN = 64;
    private static final int WAYS = 5;
    private static final int WOODED = 6;

    private static CompletableFuture<Optional<Hollow>> looking;

    private Shores() {}

    private record Found(Hollow hollow, double worth) {}

    private record Water(BlockPos at, double worth) {}

    static void look(ServerLevel level) {
        Land land = new Land(level);
        ChunkGeneratorStructureState places = level.getChunkSource().getGeneratorState();
        RegionClimate.of(level.getChunkSource().randomState()).ifPresent(layout -> looking = CompletableFuture.supplyAsync(() -> Optional.of(best(land, places, layout.at(Layout.Place.COAST))), Util.backgroundExecutor())
                .exceptionally(failed -> {
                    LOGGER.error("the search for the village behind the wall of water failed", failed);
                    return Optional.empty();
                }));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Coast coast = Coast.of(server);
        if (coast.hollow().isPresent() || !Trip.of(server).begun()) {
            return;
        }
        if (looking == null) {
            look(server.overworld());
        } else if (looking.isDone()) {
            looking.join().ifPresent(hollow -> {
                coast.settle(hollow);
                coast.show(server);
            });
            looking = coast.hollow().isPresent() ? null : looking;
        }
    }

    static Hollow best(Land land, ChunkGeneratorStructureState places, BlockPos around) {
        long started = System.nanoTime();
        int reach = Balance.get().layout().regionBlocks() / GRID;
        List<Water> waters = IntStream.rangeClosed(-reach, reach).boxed().flatMap(dx -> IntStream.rangeClosed(-reach, reach).mapToObj(dz -> around.offset(dx * GRID, 0, dz * GRID))).toList().parallelStream()
                .filter(at -> land.wet(at.getX(), at.getZ()) && land.sea(at.getX(), at.getZ()))
                .map(at -> new Water(at, Math.abs(Hollow.SEA - land.floor(at.getX(), at.getZ()) - DEEP) + landNear(land, at))).sorted(Comparator.comparingDouble(Water::worth)).limit(LOOKED_AT).toList();
        List<Found> found = waters.parallelStream().flatMap(water -> cliffs(land, places, water).stream()).toList();
        Hollow best = found.stream().min(Comparator.comparingDouble(Found::worth)).map(Found::hollow).orElseGet(() -> new Hollow(around.atY(Hollow.SEA - DEEP), around.offset(CLIFF_FAR, Hollow.SEA + 1, 0), CLIFF_NEAR));
        LOGGER.info("the village behind the wall of water lies at {}, its cliff at {}, the best of {} places, found in {} ms", best.middle().toShortString(), best.cliff().toShortString(), found.size(), (System.nanoTime() - started) / 1_000_000);
        return best;
    }

    private static int ground(Land land, int x, int z) {
        return land.open(x, z) ? 0 : land.biome(x, z).is(BiomeTags.IS_FOREST) ? WOODED : ROCKY;
    }

    private static int landNear(Land land, BlockPos at) {
        return IntStream.range(0, SIDES / 2).map(side -> {
            double angle = Math.PI * 4 * side / SIDES;
            int x = at.getX() + (int) (Math.cos(angle) * LAND_NEAR);
            int z = at.getZ() + (int) (Math.sin(angle) * LAND_NEAR);
            return land.sea(x, z) || land.wet(x, z) ? TAKEN : ground(land, x, z);
        }).min().orElse(TAKEN);
    }

    private static List<Found> cliffs(Land land, ChunkGeneratorStructureState places, Water water) {
        BlockPos at = water.at();
        List<Integer> floors = new ArrayList<>();
        for (int side = 0; side < SIDES; side += 2) {
            double angle = Math.PI * 2 * side / SIDES;
            floors.add(land.floor(at.getX() + (int) (Math.cos(angle) * Hollow.RADIUS), at.getZ() + (int) (Math.sin(angle) * Hollow.RADIUS)));
        }
        int highest = floors.stream().mapToInt(Integer::intValue).max().orElse(0);
        int lowest = floors.stream().mapToInt(Integer::intValue).min().orElse(0);
        if (highest >= Hollow.SEA - 2) {
            return List.of();
        }
        BlockPos middle = at.atY(Hollow.SEA - Mth.clamp(Hollow.SEA - land.floor(at.getX(), at.getZ()), SHALLOWEST, DEEPEST));
        List<Found> found = new ArrayList<>();
        record Way(double angle, int shore) {}
        List<Way> ways = IntStream.range(0, SIDES).mapToObj(side -> Math.PI * 2 * side / SIDES).map(angle -> new Way(angle, shore(land, at, angle))).filter(way -> way.shore() >= Hollow.RADIUS + STEP && way.shore() <= CLIFF_FAR - CLIFF_HALF)
                .sorted(Comparator.comparingInt(way -> Math.abs(way.shore() - SHORE))).limit(WAYS).toList();
        for (Way way : ways) {
            double angle = way.angle();
            int shore = way.shore();
            for (int out = Math.max(CLIFF_NEAR, shore + CLIFF_HALF); out <= CLIFF_FAR; out += STEP) {
                int x = at.getX() + (int) (Math.cos(angle) * out);
                int z = at.getZ() + (int) (Math.sin(angle) * out);
                if (!land.dry(x, z, STEP)) {
                    continue;
                }
                int high = land.surface(x, z);
                double odd = Math.max(0, CLIFF_LOW - high) * 2 + Math.max(0, high - CLIFF_HIGH) + Math.max(0, high - Hollow.SEA - (out - shore) * GENTLE) * 2;
                double wet = (land.dry(x, z, STEP * 2) ? 0 : STEP) + ground(land, x, z);
                double worth = water.worth() + odd + wet + land.spread(x, z, STEP * 2) + (highest - lowest) * SPREAD_COUNTS + out / (double) STEP * SPREAD_COUNTS;
                found.add(new Found(new Hollow(middle, new BlockPos(x, high, z), shore), worth + (alone(places, at) && alone(places, new BlockPos(x, 0, z)) ? 0 : TAKEN)));
            }
        }
        return found;
    }

    private static int shore(Land land, BlockPos at, double angle) {
        for (int out = STEP; out <= CLIFF_FAR; out += STEP / 2) {
            if (!land.wet(at.getX() + (int) (Math.cos(angle) * out), at.getZ() + (int) (Math.sin(angle) * out))) {
                return out;
            }
        }
        return CLIFF_FAR;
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
