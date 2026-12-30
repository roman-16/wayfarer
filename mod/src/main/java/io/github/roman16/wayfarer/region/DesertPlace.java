package io.github.roman16.wayfarer.region;

import io.github.roman16.wayfarer.Balance;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.DensityFunction;

public final class DesertPlace {
    private static final double INLAND = -0.11;
    private static final double RIVER = 0.06;
    private static final double RUGGED = -0.2;
    private static final double RUGGED_COUNTS = 0.75;
    private static final int FINGERPRINTS = 8;
    private static final int KEPT = 4;
    private static final int RING_STEP = 256;
    private static final int SAMPLE_STEP = 192;
    private static final int SIDES = 64;
    private static final Map<List<Double>, BlockPos> FOUND = new LinkedHashMap<>(KEPT, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<List<Double>, BlockPos> eldest) {
            return size() > KEPT;
        }
    };

    private final DensityFunction continents;
    private final DensityFunction erosion;
    private volatile BlockPos middle;
    private final DensityFunction ridges;

    DesertPlace(DensityFunction continents, DensityFunction erosion, DensityFunction ridges) {
        this.continents = continents;
        this.erosion = erosion;
        this.ridges = ridges;
    }

    public BlockPos middle() {
        BlockPos known = middle;
        if (known == null) {
            List<Double> fingerprint = new ArrayList<>();
            for (int index = 0; index < FINGERPRINTS; index++) {
                BlockPos at = around(2 * Math.PI * index / FINGERPRINTS, Balance.get().desert().nearestBlocks());
                fingerprint.add(value(continents, at.getX(), at.getZ()));
                fingerprint.add(value(erosion, at.getX(), at.getZ()));
            }
            synchronized (FOUND) {
                known = FOUND.computeIfAbsent(fingerprint, key -> find());
            }
            middle = known;
        }
        return known;
    }

    private static BlockPos around(double angle, int blocks) {
        return BlockPos.containing(Math.cos(angle) * blocks, 0, Math.sin(angle) * blocks);
    }

    private static double value(DensityFunction function, int x, int z) {
        return function.compute(new DensityFunction.SinglePointContext(x, 0, z));
    }

    private BlockPos find() {
        Balance.Desert balance = Balance.get().desert();
        List<BlockPos> spots = new ArrayList<>();
        for (int out = balance.nearestBlocks(); out <= balance.farthestBlocks(); out += RING_STEP) {
            for (int side = 0; side < SIDES; side++) {
                spots.add(around(2 * Math.PI * side / SIDES, out));
            }
        }
        record Worth(BlockPos at, double worth) {}
        return spots.parallelStream().map(at -> new Worth(at, worth(at, balance.regionBlocks()))).max(Comparator.comparingDouble(Worth::worth)).orElseThrow().at();
    }

    private double worth(BlockPos middle, int radius) {
        double worth = 0;
        int samples = 0;
        for (int dx = -radius; dx <= radius; dx += SAMPLE_STEP) {
            for (int dz = -radius; dz <= radius; dz += SAMPLE_STEP) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                samples++;
                int x = middle.getX() + dx;
                int z = middle.getZ() + dz;
                if (value(continents, x, z) < INLAND || Math.abs(value(ridges, x, z)) < RIVER) {
                    continue;
                }
                worth += value(erosion, x, z) < RUGGED ? 1 - RUGGED_COUNTS : 1;
            }
        }
        return worth / samples;
    }
}
