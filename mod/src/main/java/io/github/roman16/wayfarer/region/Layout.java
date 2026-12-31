package io.github.roman16.wayfarer.region;

import io.github.roman16.wayfarer.Balance;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;

public final class Layout {
    private static final double CLIFF_HIGH = 96;
    private static final double CLIFF_LOW = 69;
    private static final double DRY_LAND = 0.72;
    private static final double GENTLE_HIGH = 112;
    private static final double GROUND = 66;
    private static final double GROUND_PER_DEPTH = 127;
    private static final double NORTH = 0.5;
    private static final double PEAK = 164;
    private static final double SEA = -0.19;
    private static final double SEABED_HIGH = 52;
    private static final double SEABED_LOW = 42;
    private static final double SOUTH = 0.2;
    private static final double WATER = 62;
    private static final int BEST = 200;
    private static final int CELL = 128;
    private static final int EXACT = 10_000;
    private static final int FINGERPRINTS = 8;
    private static final int KEPT = 4;
    private static final int LEAST_SHORE = 4;
    private static final int SPOT_EVERY = 3;
    private static final int TRIES = 24;
    private static final int WIDEST_GAP = 118;
    private static final Map<List<Double>, Map<Place, BlockPos>> FOUND = new LinkedHashMap<>(KEPT, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<List<Double>, Map<Place, BlockPos>> eldest) {
            return size() > KEPT;
        }
    };

    private final DensityFunction continents;
    private final DensityFunction depth;
    private volatile Map<Place, BlockPos> places;

    public enum Place {
        BURNED_TOWN,
        CASTLE,
        COAST,
        DESERT,
        FOREST,
        JUNGLE,
        MOUNTAINS,
        SNOW;

        private static final List<Place> AROUND = List.of(FOREST, DESERT, COAST, JUNGLE, MOUNTAINS);
        private static final List<Place> FAR = List.of(FOREST, DESERT, JUNGLE, MOUNTAINS, COAST, SNOW, BURNED_TOWN);
    }

    Layout(NoiseRouter router, DensityFunction.Visitor bare) {
        this.continents = router.continents().mapAll(bare);
        this.depth = router.depth().mapAll(bare);
    }

    public BlockPos at(Place place) {
        return places().get(place);
    }

    public Map<Place, BlockPos> places() {
        Map<Place, BlockPos> known = places;
        if (known == null) {
            List<Double> fingerprint = new ArrayList<>();
            for (int index = 0; index < FINGERPRINTS; index++) {
                double angle = 2 * Math.PI * index / FINGERPRINTS;
                int out = Balance.get().layout().innerFrom();
                fingerprint.add(value(continents, (int) (StrictMath.cos(angle) * out), (int) (StrictMath.sin(angle) * out)));
                fingerprint.add(value(depth, (int) (StrictMath.cos(angle) * out), (int) (StrictMath.sin(angle) * out)));
            }
            synchronized (FOUND) {
                known = FOUND.computeIfAbsent(fingerprint, key -> new Search().places());
            }
            places = known;
        }
        return known;
    }

    private static double value(DensityFunction function, int x, int z) {
        return (double) (long) (function.compute(new DensityFunction.SinglePointContext(x, (int) GROUND, z)) * EXACT) / EXACT;
    }

    private record Cell(double ground, boolean sea) {}

    private record Spot(int x, int z, double out, double sea, double dry, double top, double steep, int shore, double gentle) {
        double north() {
            return -z / out;
        }

        double away(Spot other) {
            return Math.sqrt((double) (x - other.x) * (x - other.x) + (double) (z - other.z) * (z - other.z));
        }

        double bearing() {
            return Math.floorMod((int) Math.round(Math.toDegrees(StrictMath.atan2(x, -z)) * CELL), 360 * CELL) / (double) CELL;
        }
    }

    private record Fit(Spot spot, double worth) {}

    private final class Search {
        private final Balance.Layout balance = Balance.get().layout();
        private final Cell[] cells;
        private final int[][] near;
        private final int[][] wide;
        private final int half;
        private final int size;

        Search() {
            int reach = balance.outerFrom() + balance.outerWide() + balance.regionBlocks() + CELL;
            half = reach / CELL + 1;
            size = half * 2;
            near = disc(balance.regionBlocks() / 2);
            wide = disc(balance.regionBlocks());
            cells = IntStream.range(0, size * size).parallel().mapToObj(index -> {
                int x = middle(index % size);
                int z = middle(index / size);
                return new Cell(GROUND + GROUND_PER_DEPTH * value(depth, x, z), value(continents, x, z) < SEA);
            }).toArray(Cell[]::new);
        }

        private int middle(int cell) {
            return (cell - half) * CELL + CELL / 2;
        }

        private static int[][] disc(int blocks) {
            int reach = blocks / CELL;
            return IntStream.rangeClosed(-reach, reach).boxed().flatMap(dx -> IntStream.rangeClosed(-reach, reach).filter(dz -> dx * dx + dz * dz <= reach * reach).mapToObj(dz -> new int[] {dx, dz})).toArray(int[][]::new);
        }

        private List<Cell> around(int column, int row, int[][] disc) {
            return Arrays.stream(disc).filter(step -> column + step[0] >= 0 && column + step[0] < size && row + step[1] >= 0 && row + step[1] < size).map(step -> cells[(row + step[1]) * size + column + step[0]]).toList();
        }

        private boolean shore(int column, int row) {
            Cell here = cells[row * size + column];
            return here.sea() && here.ground() >= SEABED_LOW && here.ground() <= SEABED_HIGH
                    && around(column, row, new int[][] {{0, 1}, {1, 0}, {0, -1}, {-1, 0}}).stream().anyMatch(beside -> !beside.sea() && beside.ground() >= CLIFF_LOW && beside.ground() <= CLIFF_HIGH);
        }

        private Spot spot(int column, int row) {
            List<Cell> disc = around(column, row, wide);
            double[] grounds = around(column, row, near).stream().mapToDouble(Cell::ground).toArray();
            double mean = Arrays.stream(grounds).average().orElse(0);
            double steep = Math.sqrt(Arrays.stream(grounds).map(ground -> (ground - mean) * (ground - mean)).average().orElse(0));
            double sea = share(disc, Cell::sea);
            int shore = sea <= 0.2 || sea >= 0.7 ? 0
                    : (int) Arrays.stream(wide).filter(step -> column + step[0] > 0 && column + step[0] < size - 1 && row + step[1] > 0 && row + step[1] < size - 1 && shore(column + step[0], row + step[1])).count();
            int x = middle(column);
            int z = middle(row);
            return new Spot(x, z, Math.sqrt((double) x * x + (double) z * z), sea, 1 - share(disc, cell -> cell.sea() || cell.ground() < WATER), disc.stream().mapToDouble(Cell::ground).max().orElse(0), steep, shore, share(disc, cell -> !cell.sea() && cell.ground() >= WATER && cell.ground() <= GENTLE_HIGH));
        }

        private static double share(List<Cell> disc, Predicate<Cell> what) {
            return disc.stream().filter(what).count() / (double) disc.size();
        }

        private double worth(Place place, Spot spot) {
            if (place == Place.COAST) {
                return spot.sea() < 0.28 || spot.sea() > 0.62 || spot.shore() < LEAST_SHORE ? Double.NEGATIVE_INFINITY : 1 + Math.min(8, spot.shore()) / 10.0 - Math.abs(spot.sea() - 0.45) * 2;
            }
            boolean fits = spot.dry() >= DRY_LAND && switch (place) {
                case DESERT, JUNGLE -> spot.north() <= -SOUTH;
                case MOUNTAINS -> spot.top() >= PEAK;
                case SNOW -> spot.north() >= NORTH;
                default -> true;
            };
            double flat = -spot.steep() / 25;
            return !fits ? Double.NEGATIVE_INFINITY : spot.dry() + switch (place) {
                case BURNED_TOWN -> spot.gentle() + flat;
                case CASTLE -> spot.gentle() + 1.5 * flat;
                case COAST -> 0;
                case DESERT, JUNGLE -> flat - 1.2 * spot.north();
                case FOREST -> 2 * spot.gentle() + flat / 2;
                case MOUNTAINS -> 0.6 + 0.3 * spot.north();
                case SNOW -> 1.2 * spot.north() + flat / 2;
            };
        }

        private List<Fit> best(List<Spot> spots, Place place, int from, int wide) {
            return spots.stream().filter(spot -> spot.out() >= from && spot.out() <= from + wide).map(spot -> new Fit(spot, worth(place, spot))).filter(fit -> fit.worth() > Double.NEGATIVE_INFINITY)
                    .sorted(Comparator.comparingDouble(Fit::worth).reversed().thenComparingInt(fit -> fit.spot().x()).thenComparingInt(fit -> fit.spot().z())).limit(BEST).toList();
        }

        private double score(Map<Place, Fit> laid) {
            double score = laid.values().stream().mapToDouble(Fit::worth).sum();
            Fit[] all = laid.values().toArray(Fit[]::new);
            for (int one = 0; one < all.length; one++) {
                for (int other = one + 1; other < all.length; other++) {
                    double away = all[one].spot().away(all[other].spot());
                    score -= away < balance.apartBlocks() ? 2 + (balance.apartBlocks() - away) / 400 : 0;
                }
            }
            double[] bearings = Place.AROUND.stream().mapToDouble(place -> laid.get(place).spot().bearing()).sorted().toArray();
            double least = 360;
            double most = 0;
            for (int each = 0; each < bearings.length; each++) {
                double gap = Mth.positiveModulo(bearings[(each + 1) % bearings.length] - bearings[each], 360);
                least = Math.min(least, gap);
                most = Math.max(most, gap);
            }
            return score + least / 30 - Math.max(0, most - 110) / 60 - (most > WIDEST_GAP ? 3 + (most - WIDEST_GAP) / 10 : 0);
        }

        private Map<Place, BlockPos> places() {
            List<int[]> steps = new ArrayList<>();
            for (int row = 0; row < size; row += SPOT_EVERY) {
                for (int column = 0; column < size; column += SPOT_EVERY) {
                    steps.add(new int[] {column, row});
                }
            }
            double farthest = balance.outerFrom() + balance.outerWide();
            List<Spot> spots = steps.parallelStream().filter(step -> Math.hypot(middle(step[0]), middle(step[1])) <= farthest + CELL).map(step -> spot(step[0], step[1])).toList();
            Map<Place, List<Fit>> fits = new EnumMap<>(Place.class);
            for (Place place : Place.FAR) {
                List<Fit> found = switch (place) {
                    case COAST -> best(spots, place, balance.coastFrom(), balance.coastWide());
                    case BURNED_TOWN, SNOW -> best(spots, place, balance.outerFrom(), balance.outerWide());
                    default -> best(spots, place, balance.innerFrom(), balance.innerWide());
                };
                fits.put(place, found.isEmpty() ? anywhere(spots, place) : found);
            }
            Map<Place, Fit> laid = laid(fits);
            List<Fit> middles = best(spots, Place.CASTLE, balance.castleFrom(), balance.castleWide());
            Map<Place, BlockPos> places = new EnumMap<>(Place.class);
            laid.forEach((place, fit) -> places.put(place, new BlockPos(fit.spot().x(), 0, fit.spot().z())));
            Spot castle = middles.stream().map(Fit::spot).filter(spot -> laid.values().stream().allMatch(fit -> fit.spot().away(spot) >= balance.castleApartBlocks())).findFirst()
                    .or(() -> middles.stream().map(Fit::spot).findFirst()).orElse(new Spot(balance.castleFrom(), 0, balance.castleFrom(), 0, 0, 0, 0, 0, 0));
            places.put(Place.CASTLE, new BlockPos(castle.x(), 0, castle.z()));
            return Map.copyOf(places);
        }

        private List<Fit> anywhere(List<Spot> spots, Place place) {
            Comparator<Spot> nearest = Comparator.comparingDouble(spot -> place == Place.COAST ? Math.abs(spot.sea() - 0.45) : 1 - spot.dry());
            return spots.stream().filter(spot -> spot.out() >= balance.innerFrom()).sorted(nearest).limit(BEST).map(spot -> new Fit(spot, 0)).toList();
        }

        private Map<Place, Fit> laid(Map<Place, List<Fit>> fits) {
            Random random = new Random(TRIES);
            Map<Place, Fit> best = Map.of();
            double most = Double.NEGATIVE_INFINITY;
            for (int attempt = 0; attempt < TRIES; attempt++) {
                Map<Place, Fit> laid = new EnumMap<>(Place.class);
                Place.FAR.forEach(place -> laid.put(place, fits.get(place).get(random.nextInt(fits.get(place).size()))));
                double score = score(laid);
                boolean better = true;
                while (better) {
                    better = false;
                    for (Place place : Place.FAR) {
                        for (Fit fit : fits.get(place)) {
                            Fit before = laid.put(place, fit);
                            double now = score(laid);
                            if (now > score + 1e-6) {
                                score = now;
                                better = true;
                            } else {
                                laid.put(place, before);
                            }
                        }
                    }
                }
                if (score > most + 1e-6) {
                    most = score;
                    best = Map.copyOf(laid);
                }
            }
            return best;
        }
    }
}
