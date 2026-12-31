package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class Rocks extends Feature<NoneFeatureConfiguration> {
    private static final BlockState[] STRATA = {Blocks.TERRACOTTA.defaultBlockState(), Blocks.BROWN_TERRACOTTA.defaultBlockState(), Blocks.TERRACOTTA.defaultBlockState(), Blocks.PACKED_MUD.defaultBlockState(),
            Blocks.TERRACOTTA.defaultBlockState(), Blocks.RED_TERRACOTTA.defaultBlockState(), Blocks.BROWN_TERRACOTTA.defaultBlockState(), Blocks.GRANITE.defaultBlockState()};
    private static final double CAMPS_SHARE = 0.7;
    private static final double ROCKS_SHARE = 1.05;
    private static final int CAMP_EVERY = 5;
    private static final int CAMP_HIGH = 3;
    private static final int CAMP_RADIUS = 13;
    private static final int CELL = 40;
    private static final int CHUNK = 16;
    private static final int CORNERS = 3;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int FOOT = 4;
    private static final int KINDS = 20;
    private static final int STEEPEST = 12;
    private static final int STRAY = 11;

    public Rocks() {
        super(NoneFeatureConfiguration.CODEC);
    }

    enum Kind {
        ARCH,
        BONES,
        CAMP,
        CRATER,
        SLAB,
        SPIRE,
        TWINS
    }

    record Rock(int x, int z, Kind kind, int seed) {
        int dice(int salt, int sides) {
            return Math.floorMod(Mth.murmurHash3Mixer(seed + salt * 7919), sides);
        }
    }

    static Optional<Rock> rock(BlockPos middle, int cellX, int cellZ) {
        int seed = Mth.murmurHash3Mixer(Mth.murmurHash3Mixer(cellX * 341873 + middle.getX()) + cellZ * 132897 + middle.getZ());
        boolean camp = Math.floorMod(cellX, CAMP_EVERY) == 0 && Math.floorMod(cellZ, CAMP_EVERY) == 0;
        int x = middle.getX() + cellX * CELL + (camp ? 0 : Math.floorMod(seed >> 3, STRAY * 2 + 1) - STRAY);
        int z = middle.getZ() + cellZ * CELL + (camp ? 0 : Math.floorMod(seed >> 11, STRAY * 2 + 1) - STRAY);
        if (camp) {
            x = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(x), CHUNK / 2);
            z = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(z), CHUNK / 2);
        }
        double share = Math.hypot(x - middle.getX(), z - middle.getZ()) / Balance.get().layout().regionBlocks();
        if (share > ROCKS_SHARE) {
            return Optional.empty();
        }
        if (camp && share < CAMPS_SHARE) {
            return Optional.of(new Rock(x, z, Kind.CAMP, seed));
        }
        int dice = Math.floorMod(seed >> 19, KINDS);
        Kind kind = dice < 8 ? Kind.SLAB : dice < 12 ? Kind.TWINS : dice < 15 ? Kind.SPIRE : dice < 17 ? Kind.ARCH : dice < 19 ? Kind.CRATER : Kind.BONES;
        return Optional.of(new Rock(x, z, kind, seed));
    }

    static List<Rock> near(BlockPos middle, double x, double z, int blocks) {
        List<Rock> near = new ArrayList<>();
        int reach = blocks / CELL + 2;
        int atX = (int) Math.round((x - middle.getX()) / CELL);
        int atZ = (int) Math.round((z - middle.getZ()) / CELL);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                rock(middle, atX + dx, atZ + dz).filter(rock -> Math.hypot(rock.x() - x, rock.z() - z) <= blocks).ifPresent(near::add);
            }
        }
        return near;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        Optional<BlockPos> middle = RegionClimate.laid().map(layout -> layout.at(Layout.Place.DESERT));
        if (middle.isEmpty()) {
            return false;
        }
        WorldGenLevel level = context.level();
        int minX = SectionPos.blockToSectionCoord(context.origin().getX()) * CHUNK;
        int minZ = SectionPos.blockToSectionCoord(context.origin().getZ()) * CHUNK;
        boolean placed = false;
        for (Rock rock : near(middle.get(), minX + CHUNK / 2.0, minZ + CHUNK / 2.0, CHUNK)) {
            if (rock.x() >= minX && rock.x() < minX + CHUNK && rock.z() >= minZ && rock.z() < minZ + CHUNK && dry(level, rock) && gentle(level, rock)) {
                raise(level, rock);
                placed = true;
            }
        }
        return placed;
    }

    private static boolean dry(LevelAccessor level, Rock rock) {
        BlockPos ground = Ground.top(level, rock.x(), rock.z());
        return level.getFluidState(ground).isEmpty() && level.getBlockState(ground).is(Hearing.GROUND);
    }

    private static boolean gentle(LevelAccessor level, Rock rock) {
        int reach = rock.kind() == Kind.CAMP ? CHUNK : CHUNK / 2;
        IntSummaryStatistics heights = IntStream.range(0, CORNERS * CORNERS)
                .map(each -> Ground.top(level, rock.x() + (each % CORNERS - 1) * reach, rock.z() + (each / CORNERS - 1) * reach).getY()).summaryStatistics();
        return heights.getMax() - heights.getMin() <= STEEPEST;
    }

    static void raise(LevelAccessor level, Rock rock) {
        switch (rock.kind()) {
            case ARCH -> arch(level, rock);
            case BONES -> bones(level, rock);
            case CAMP -> mesa(level, rock, CAMP_RADIUS, CAMP_HIGH);
            case CRATER -> Ground.crater(level, rock.x(), rock.z(), 5 + rock.dice(1, 3), rock.dice(2, 3) == 0);
            case SLAB -> mesa(level, rock, 3 + rock.dice(1, 3), 2 + rock.dice(2, 3));
            case SPIRE -> spire(level, rock);
            case TWINS -> twins(level, rock);
        }
    }

    private static BlockState stone(Rock rock, int x, int y, int z) {
        int bend = (int) Math.round(Math.sin((x + rock.dice(9, 16)) * 0.23) + Math.sin((z + rock.dice(8, 16)) * 0.19));
        return STRATA[Math.floorMod(y + bend + rock.dice(7, STRATA.length), STRATA.length)];
    }

    private static void column(LevelAccessor level, Rock rock, int x, int z, int from, int to) {
        for (int y = from; y <= to; y++) {
            level.setBlock(new BlockPos(x, y, z), stone(rock, x, y, z), FLAGS);
        }
    }

    private static int ground(LevelAccessor level, int x, int z) {
        BlockPos top = Ground.top(level, x, z);
        while (level.getBlockState(top).canBeReplaced() && top.getY() > level.getMinBuildHeight()) {
            top = top.below();
        }
        return top.getY();
    }

    private static double rough(Rock rock, double angle) {
        return Math.sin(angle * 3 + rock.dice(3, 7)) * 0.12 + Math.sin(angle * 5 + rock.dice(4, 7)) * 0.08;
    }

    private static void mesa(LevelAccessor level, Rock rock, int radius, int high) {
        int base = ground(level, rock.x(), rock.z());
        double ramp = rock.dice(5, 8) * Math.PI / 4;
        int reach = radius + high + 2;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double angle = Math.atan2(dz, dx);
                double edge = radius * (1 + rough(rock, angle));
                double out = Math.hypot(dx, dz) - edge;
                double off = Math.abs(Mth.wrapDegrees(Math.toDegrees(angle - ramp)));
                double slope = off < 38 ? 1 : off < 70 ? 2 : 8;
                int top = out <= 0 ? base + high : (int) Math.floor(base + high - out * slope);
                int here = ground(level, rock.x() + dx, rock.z() + dz);
                if (out <= high + 1 && top > here) {
                    column(level, rock, rock.x() + dx, rock.z() + dz, here - FOOT, top);
                } else if (out <= 0) {
                    column(level, rock, rock.x() + dx, rock.z() + dz, base - FOOT, base + high);
                    for (int y = base + high + 1; y <= here + 1; y++) {
                        level.setBlock(new BlockPos(rock.x() + dx, y, rock.z() + dz), Blocks.AIR.defaultBlockState(), FLAGS);
                    }
                }
            }
        }
    }

    private static void spire(LevelAccessor level, Rock rock) {
        mesa(level, rock, 4, 1);
        int base = ground(level, rock.x(), rock.z());
        int high = 7 + rock.dice(1, 6);
        double lean = rock.dice(2, 8) * Math.PI / 4;
        for (int up = 0; up <= high; up++) {
            double share = up / (double) high;
            double radius = 2.6 - 1.1 * share + (share > 0.7 ? 0.7 : 0);
            double midX = rock.x() + Math.cos(lean) * share * 2.4;
            double midZ = rock.z() + Math.sin(lean) * share * 2.4;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    int x = rock.x() + dx;
                    int z = rock.z() + dz;
                    if (Math.hypot(x - midX, z - midZ) <= radius * (1 + rough(rock, Math.atan2(z - midZ, x - midX)))) {
                        column(level, rock, x, z, base + up, base + up);
                    }
                }
            }
        }
    }

    private static void twins(LevelAccessor level, Rock rock) {
        double turn = rock.dice(1, 8) * Math.PI / 4;
        for (int side = -1; side <= 1; side += 2) {
            int x = rock.x() + (int) Math.round(Math.cos(turn) * 3.4 * side);
            int z = rock.z() + (int) Math.round(Math.sin(turn) * 3.4 * side);
            double radius = side < 0 ? 3.2 : 2.3;
            int base = ground(level, x, z);
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    double out = Math.hypot(dx, dz) / (radius * (1 + rough(rock, Math.atan2(dz, dx))));
                    if (out <= 1.05) {
                        int top = base + (int) Math.round((radius - 0.6) * Math.sqrt(Math.max(0, 1.12 - out * out)));
                        column(level, rock, x + dx, z + dz, ground(level, x + dx, z + dz) - FOOT, top);
                    }
                }
            }
        }
    }

    private static void arch(LevelAccessor level, Rock rock) {
        double turn = rock.dice(1, 4) * Math.PI / 4;
        int half = 6;
        int high = 6 + rock.dice(2, 3);
        int base = ground(level, rock.x(), rock.z());
        for (int along = -half - 2; along <= half + 2; along++) {
            double share = along / (double) half;
            double rise = Math.sqrt(Math.max(0, 1 - share * share)) * high;
            for (int across = -2; across <= 2; across++) {
                double thick = 2.1 - Math.abs(across) * 0.55;
                int x = rock.x() + (int) Math.round(Math.cos(turn) * along - Math.sin(turn) * across);
                int z = rock.z() + (int) Math.round(Math.sin(turn) * along + Math.cos(turn) * across);
                int under = ground(level, x, z);
                boolean leg = Math.abs(along) >= half - 1;
                column(level, rock, x, z, leg ? under - FOOT : base + (int) Math.round(rise - thick * 0.4), base + (int) Math.round(leg ? Math.max(rise, 2 - (Math.abs(along) - half)) : rise + thick));
            }
        }
    }

    private static void bones(LevelAccessor level, Rock rock) {
        Direction.Axis axis = rock.dice(1, 2) == 0 ? Direction.Axis.X : Direction.Axis.Z;
        Direction along = Direction.get(Direction.AxisDirection.POSITIVE, axis);
        Direction aside = along.getClockWise();
        for (int rib = -4; rib <= 4; rib++) {
            BlockPos spine = new BlockPos(rock.x(), 0, rock.z()).relative(along, rib);
            int base = ground(level, spine.getX(), spine.getZ());
            if (rib != 4) {
                bone(level, spine.atY(base + (rib % 3 == 0 ? 1 : 0)), axis);
            }
            if (rib % 2 != 0 || rib == 4) {
                continue;
            }
            int wide = 3 - Math.abs(rib) / 3;
            for (int side = -1; side <= 1; side += 2) {
                int tall = 4 - Math.abs(rib) / 2 - (rock.dice(rib + side * 11, 3) == 0 ? 2 : 0);
                BlockPos foot = spine.relative(aside, side * wide);
                int ground = ground(level, foot.getX(), foot.getZ());
                for (int up = 0; up <= tall; up++) {
                    bone(level, foot.relative(aside, up == tall && tall > 2 ? -side : 0).atY(ground + up), Direction.Axis.Y);
                }
            }
        }
    }

    private static void bone(LevelAccessor level, BlockPos at, Direction.Axis axis) {
        level.setBlock(at, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), FLAGS);
    }
}
