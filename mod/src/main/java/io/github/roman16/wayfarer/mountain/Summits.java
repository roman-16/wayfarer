package io.github.roman16.wayfarer.mountain;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Summits {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double GENTLE = 0.5;
    private static final double STEEP = 0.75;
    private static final int ALONE_CHUNKS = 5;
    private static final int BESIDE = 40;
    private static final int BUILT = 256;
    private static final int CELL = 8;
    private static final int COARSE = 16;
    private static final int CROWN = 28;
    private static final int CUT = 9;
    private static final int DROP = 136;
    private static final int FAR = 480;
    private static final int FARTHEST = 640;
    private static final int GRID = 32;
    private static final int HIDES = 48;
    private static final int HIGHEST = 288;
    private static final int LONG = 720;
    private static final int TOPS = 4;
    private static final int TOPS_APART = 160;
    private static final List<Move> MOVES = List.of(new Move(0, 1), new Move(1, 0), new Move(0, -1), new Move(-1, 0), new Move(1, 1), new Move(1, -1), new Move(-1, 1), new Move(-1, -1), new Move(1, 2), new Move(2, 1), new Move(-1, 2), new Move(2, -1), new Move(1, -2), new Move(-2, 1), new Move(-1, -2), new Move(-2, -1));
    private static final Move STILL = new Move(0, 0);

    private static CompletableFuture<Optional<Peak>> looking;

    private Summits() {}

    private record Cell(int x, int z) {
        double away(Cell other) {
            return Math.hypot(x - other.x, z - other.z);
        }
    }

    private record Move(int x, int z) {
        boolean bends(Move next) {
            return x * next.x + z * next.z >= 0;
        }

        Cell from(Cell cell, int step) {
            return new Cell(cell.x() + x * step, cell.z() + z * step);
        }
    }

    private record Bend(Cell cell, Move by) {}

    private record Reached(Bend bend, double cost) {}

    private record Found(Peak peak, double worth) {}

    private static void look(ServerLevel level) {
        Land land = new Land(level);
        ChunkGeneratorStructureState places = level.getChunkSource().getGeneratorState();
        RegionClimate.of(level.getChunkSource().randomState()).ifPresent(layout -> looking = CompletableFuture.supplyAsync(() -> best(land, places, layout.at(Layout.Place.MOUNTAINS)), Util.backgroundExecutor()).exceptionally(failed -> {
            LOGGER.error("the search for the library's peak failed", failed);
            return Optional.empty();
        }));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Mountains mountains = Mountains.of(server);
        if (mountains.peak().isPresent() || !Trip.of(server).begun()) {
            return;
        }
        if (looking == null) {
            look(server.overworld());
        } else if (looking.isDone()) {
            looking.join().ifPresent(peak -> {
                mountains.settle(peak);
                mountains.show(server);
            });
            looking = mountains.peak().isPresent() ? null : looking;
        }
    }

    static Optional<Peak> best(Land land, ChunkGeneratorStructureState places, BlockPos around) {
        long started = System.nanoTime();
        int reach = Balance.get().layout().regionBlocks() / GRID;
        List<Cell> grid = IntStream.rangeClosed(-reach, reach).boxed().flatMap(dx -> IntStream.rangeClosed(-reach, reach).mapToObj(dz -> new Cell(around.getX() + dx * GRID, around.getZ() + dz * GRID))).toList();
        Map<Cell, Integer> heights = grid.parallelStream().collect(Collectors.toConcurrentMap(cell -> cell, cell -> land.surface(cell.x(), cell.z())));
        List<Cell> high = grid.stream().sorted(Comparator.comparingInt((Cell cell) -> heights.get(cell)).reversed()).toList();
        List<Cell> tops = new ArrayList<>();
        for (Cell cell : high) {
            if (tops.size() == TOPS) {
                break;
            }
            if (tops.stream().allMatch(other -> other.away(cell) > TOPS_APART)) {
                Cell top = climb(land, cell);
                if (tops.stream().allMatch(other -> other.away(top) > TOPS_APART)) {
                    tops.add(top);
                }
            }
        }
        Optional<Found> best = tops.parallelStream().flatMap(top -> way(land, places, top).stream()).min(Comparator.comparingDouble(Found::worth));
        LOGGER.info("the library stands at {}, the way up is {} blocks long, the best of {} peaks, found in {} ms", best.map(found -> found.peak().base().toShortString()).orElse("no place"),
                best.map(found -> Math.round(found.peak().length())).orElse(0L), tops.size(), (System.nanoTime() - started) / 1_000_000);
        return best.map(Found::peak);
    }

    private static Cell climb(Land land, Cell from) {
        Cell top = from;
        while (true) {
            Cell here = top;
            Cell higher = MOVES.stream().map(move -> move.from(here, CELL)).max(Comparator.comparingInt(cell -> land.surface(cell.x(), cell.z()))).orElseThrow();
            if (land.surface(higher.x(), higher.z()) <= land.surface(here.x(), here.z())) {
                return here;
            }
            top = higher;
        }
    }

    private static Optional<Found> way(Land land, ChunkGeneratorStructureState places, Cell top) {
        for (double steepest = GENTLE; steepest <= STEEP; steepest += 0.125) {
            double slope = steepest;
            Optional<List<Cell>> down = down(land, top, slope, COARSE, cell -> true).flatMap(rough -> down(land, top, slope, CELL, cell -> rough.stream().anyMatch(near -> near.away(cell) <= BESIDE)));
            if (down.isPresent()) {
                Peak peak = lay(land, top, down.get());
                double worth = Math.abs(peak.length() - LONG) + (steepest - GENTLE) * LONG + (HIGHEST - Math.min(HIGHEST, peak.base().getY())) * 2 + (alone(places, peak.base()) ? 0 : BUILT);
                return Optional.of(new Found(peak, worth));
            }
        }
        return Optional.empty();
    }

    private static Optional<List<Cell>> down(Land land, Cell top, double steepest, int step, Predicate<Cell> allowed) {
        int summit = land.surface(top.x(), top.z());
        Bend start = new Bend(top, STILL);
        Map<Bend, Double> cost = new HashMap<>(Map.of(start, 0.0));
        Map<Bend, Bend> from = new HashMap<>();
        PriorityQueue<Reached> open = new PriorityQueue<>(Comparator.comparingDouble(Reached::cost).thenComparingInt(reached -> reached.bend().cell().x()).thenComparingInt(reached -> reached.bend().cell().z()));
        open.add(new Reached(start, 0));
        while (!open.isEmpty()) {
            Reached next = open.poll();
            Bend bend = next.bend();
            Cell here = bend.cell();
            if (next.cost() > cost.get(bend)) {
                continue;
            }
            int height = land.surface(here.x(), here.z());
            if (summit - height >= DROP && here.away(top) > FAR) {
                List<Cell> way = new ArrayList<>();
                for (Bend each = bend; each != null; each = from.get(each)) {
                    way.add(each.cell());
                }
                return Optional.of(way);
            }
            for (Move move : MOVES) {
                Cell to = move.from(here, step);
                if (!bend.by().bends(move) || to.away(top) > FARTHEST || !allowed.test(to) || land.surface(to.x(), to.z()) <= land.seaLevel()) {
                    continue;
                }
                double far = to.away(here);
                double slope = Math.abs(land.surface(to.x(), to.z()) - height) / far;
                double sum = next.cost() + far * (1 + 3 * slope * slope + hidden(land, to) / 32.0);
                Bend after = new Bend(to, move);
                if ((slope <= steepest || here.equals(top)) && sum < cost.getOrDefault(after, Double.MAX_VALUE)) {
                    cost.put(after, sum);
                    from.put(after, bend);
                    open.add(new Reached(after, sum));
                }
            }
        }
        return Optional.empty();
    }

    private static double hidden(Land land, Cell cell) {
        int here = land.surface(cell.x(), cell.z());
        int around = 0;
        for (Direction way : Direction.Plane.HORIZONTAL) {
            around += land.surface(cell.x() + way.getStepX() * HIDES, cell.z() + way.getStepZ() * HIDES) - here;
        }
        return Mth.clamp(around / 4.0 + 24, 0, 48);
    }

    private static Peak lay(Land land, Cell top, List<Cell> up) {
        int base = Math.min(HIGHEST, land.surface(top.x(), top.z()) - CUT);
        BlockPos middle = new BlockPos(top.x(), base, top.z());
        List<Cell> outside = up.stream().takeWhile(cell -> cell.away(top) > CROWN).toList();
        Cell last = outside.getLast();
        Direction front = Direction.getNearest(last.x() - top.x(), 0, last.z() - top.z());
        List<BlockPos> way = new ArrayList<>(List.of(middle.relative(front, Peak.TERRACE)));
        double height = base;
        for (Cell cell : outside.reversed()) {
            double far = Math.hypot(cell.x() - way.getLast().getX(), cell.z() - way.getLast().getZ());
            height = Mth.clamp(land.surface(cell.x(), cell.z()), height - far * GENTLE, height + far * GENTLE);
            way.add(BlockPos.containing(cell.x(), height, cell.z()));
        }
        return new Peak(middle, front, List.copyOf(way.reversed()));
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
