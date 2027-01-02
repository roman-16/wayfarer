package io.github.roman16.wayfarer.end;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;

final class Woods {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int FARTHEST = 3072;
    private static final int HALF = 32;
    private static final int HOMES_BLOCKS = 128;
    private static final int NEAREST = 96;
    private static final int PLACES_BLOCKS = 192;
    private static final int STEEP = 20;
    private static final int STEP = 64;
    private static CompletableFuture<Optional<BlockPos>> search;
    private static BlockPos around = BlockPos.ZERO;

    private Woods() {}

    static void looks(ServerLevel level, BlockPos fire) {
        if (search != null && around.closerThan(fire, STEP)) {
            return;
        }
        around = fire.immutable();
        Land land = new Land(level);
        List<BlockPos> homes = Trip.of(level.getServer()).homes(level);
        List<BlockPos> places = Stream.concat(Regions.all(level.getServer()).stream().flatMap(region -> region.beam().stream()), Trip.of(level.getServer()).places().stream()).toList();
        search = CompletableFuture.supplyAsync(() -> {
            for (int out = NEAREST; out <= FARTHEST; out += STEP) {
                Optional<BlockPos> found = ring(around, out).filter(at -> wood(land, at) && clear(homes, at, HOMES_BLOCKS) && clear(places, at, PLACES_BLOCKS)).findFirst();
                if (found.isPresent()) {
                    return found.map(at -> at.atY(land.surface(at.getX(), at.getZ())));
                }
            }
            return ring(around, NEAREST * 2).filter(at -> land.dry(at.getX(), at.getZ(), HALF)).findFirst().map(at -> at.atY(land.surface(at.getX(), at.getZ())));
        }).exceptionally(failed -> {
            LOGGER.error("the search for the nearest wood failed: {}", failed.toString());
            return Optional.empty();
        });
    }

    private static Stream<BlockPos> ring(BlockPos around, int out) {
        int spots = Math.max(8, out / 24);
        return IntStream.range(0, spots).mapToObj(each -> {
            double angle = Math.PI * 2 * each / spots;
            return around.offset((int) Math.round(Math.cos(angle) * out), 0, (int) Math.round(Math.sin(angle) * out));
        });
    }

    private static boolean wood(Land land, BlockPos at) {
        return land.wooded(at.getX(), at.getZ()) && Stream.of(at.north(HALF), at.south(HALF), at.east(HALF), at.west(HALF)).allMatch(edge -> land.wooded(edge.getX(), edge.getZ()))
                && land.dry(at.getX(), at.getZ(), HALF) && land.spread(at.getX(), at.getZ(), HALF) <= STEEP;
    }

    private static boolean clear(List<BlockPos> places, BlockPos at, int blocks) {
        return places.stream().noneMatch(place -> Math.hypot(place.getX() - at.getX(), place.getZ() - at.getZ()) < blocks);
    }

    static Optional<BlockPos> found(BlockPos fire) {
        return search == null || !search.isDone() ? Optional.empty() : Optional.of(search.join().orElse(fire));
    }

    static void forget() {
        search = null;
    }
}
