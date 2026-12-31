package io.github.roman16.wayfarer.jungle;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

final class Slabs {
    static final int LAST = 3;
    private static final int ACROSS = 4;
    private static final int ALONG = 11;
    private static final int SPARED = 4;
    private static final int WIDE = 3;

    private static final Map<Strewn, Set<Slab>> KNOWN = new ConcurrentHashMap<>();

    private Slabs() {}

    private record Strewn(Grounds grounds, int room) {}

    record Slab(int room, int row, int column) {}

    static int rows(int room) {
        return room == 0 ? ALONG - 1 : room == LAST ? ACROSS : 0;
    }

    static Optional<Slab> under(Grounds grounds, Vec3 at) {
        return grounds.room(at).flatMap(room -> {
            Grounds.Local local = grounds.local(room, at);
            int row = Math.floorDiv(Grounds.HALF - (int) Math.round(local.along()), WIDE);
            int column = Math.floorDiv((int) Math.round(local.out()) - Grounds.FOOT - 1, WIDE);
            return row < 1 || row >= rows(room) || column < 0 || column >= ACROSS ? Optional.empty() : Optional.of(new Slab(room, row, column));
        });
    }

    static List<BlockPos> blocks(Grounds grounds, Slab slab) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int along = 0; along < WIDE; along++) {
            for (int out = 0; out < WIDE; out++) {
                blocks.add(grounds.side(slab.room()).at(Grounds.HALF - slab.row() * WIDE - along, Grounds.floor(slab.room()), Grounds.FOOT + 1 + slab.column() * WIDE + out));
            }
        }
        return blocks;
    }

    static Vec3 middle(Grounds grounds, Slab slab) {
        return grounds.at(slab.room(), Grounds.HALF - slab.row() * WIDE - 1, Grounds.floor(slab.room()) + 1, Grounds.FOOT + 2 + slab.column() * WIDE);
    }

    static Set<Slab> loose(Grounds grounds, int room) {
        return KNOWN.computeIfAbsent(new Strewn(grounds, room), key -> strew(grounds, room));
    }

    private static Set<Slab> strew(Grounds grounds, int room) {
        RandomSource random = RandomSource.create(grounds.base().asLong() + room);
        Set<Slab> loose = strew(random, room);
        while (!everyColumnFalls(loose, room)) {
            loose = strew(random, room);
        }
        return loose;
    }

    private static boolean everyColumnFalls(Set<Slab> loose, int room) {
        return rows(room) < 2 || IntStream.range(0, ACROSS).allMatch(column -> loose.stream().filter(slab -> slab.column() == column).count() >= rows(room) / 3);
    }

    private static Set<Slab> strew(RandomSource random, int room) {
        Set<Slab> loose = new LinkedHashSet<>();
        int column = random.nextInt(ACROSS);
        for (int row = 1; row < rows(room); row++) {
            int next = Mth.clamp(column + random.nextInt(3) - 1, 0, ACROSS - 1);
            for (int each = 0; each < ACROSS; each++) {
                if (each != column && each != next && random.nextInt(SPARED) != 0) {
                    loose.add(new Slab(room, row, each));
                }
            }
            column = next;
        }
        return loose;
    }

    static List<Slab> firm(Grounds grounds, int room) {
        Set<Slab> loose = loose(grounds, room);
        List<Slab> firm = new ArrayList<>();
        for (int row = 1; row < rows(room); row++) {
            for (int column = 0; column < ACROSS; column++) {
                Slab slab = new Slab(room, row, column);
                if (!loose.contains(slab)) {
                    firm.add(slab);
                }
            }
        }
        return firm;
    }
}
