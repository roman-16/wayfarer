package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;

final class Trail {
    static final int PART = 48;
    private static final double[] CAVES = {0.4, 0.72};
    private static final double BESIDE = 2.3;
    private static final double FREE = 1.2;
    private static final double WIDE = 1.5;
    private static final int CAVE_OUT = 9;
    private static final int CLEARED = 4;
    private static final int FLAGS_APART = 16;
    private static final int HELD_UP = 10;
    private static final int LEES_APART = 13;
    private static final int OVER = 16;
    private static final int STRAIGHT = 8;

    private final ServerLevel level;
    private final Peak peak;
    private final Sketch sketch = new Sketch();
    private final Set<Long> trod;

    private Trail(ServerLevel level, Peak peak) {
        this.level = level;
        this.peak = peak;
        this.trod = trod(peak);
    }

    record Cave(BlockPos middle, Direction mouth) {}

    private record Spot(BlockPos at, boolean half, double far, double away) {}

    static int parts(Peak peak) {
        return (int) Math.ceil(peak.length() / PART);
    }

    static BlockPos middle(Peak peak, int part) {
        return BlockPos.containing(peak.step((part + 0.5) * PART).at());
    }

    static Sketch plan(ServerLevel level, Peak peak, int part) {
        Trail trail = new Trail(level, peak);
        double length = peak.length();
        double from = part * (double) PART;
        double to = Math.min(length, from + PART);
        for (int each = 0; each < CAVES.length; each++) {
            double at = CAVES[each] * length;
            if (at >= from && at < to) {
                trail.cave(cave(level, peak, each), each == 0);
            }
        }
        double start = Math.max(0, from - OVER);
        double end = Math.min(length, to + OVER);
        trail.tread(start, end);
        for (double far = start; far < end; far++) {
            if (Math.floorMod((int) far, LEES_APART) == LEES_APART / 2 && far < length - LEES_APART) {
                trail.lee(peak.step(far), (int) far / LEES_APART);
            }
            if (Math.floorMod((int) far, FLAGS_APART) == 0) {
                trail.flag(peak.step(far), (int) far / FLAGS_APART);
            }
        }
        for (int each = 0; each < CAVES.length; each++) {
            double at = CAVES[each] * length;
            if (at >= from && at < to) {
                trail.passage(cave(level, peak, each), peak.step(at));
            }
        }
        return trail.sketch;
    }

    private static Block rock(BlockPos at) {
        return switch (Works.mix(new BlockPos(at.getX() / 2, at.getY() / 2, at.getZ() / 2), 8)) {
            case 0, 1, 2, 3 -> Blocks.STONE;
            case 4, 5 -> Blocks.ANDESITE;
            case 6 -> Blocks.TUFF;
            default -> Blocks.COBBLESTONE;
        };
    }

    private static Block trodden(BlockPos at) {
        return switch (Works.mix(at, 7)) {
            case 0, 1 -> Blocks.GRAVEL;
            case 2, 3 -> Blocks.COARSE_DIRT;
            case 4 -> Blocks.COBBLESTONE;
            case 5 -> Blocks.ANDESITE;
            default -> Blocks.STONE;
        };
    }

    private void tread(double start, double end) {
        Map<Long, Spot> spots = new HashMap<>();
        for (double far = Math.max(0, start - WIDE * 2); far < Math.min(peak.length(), end + WIDE * 2); far += 0.5) {
            Peak.Step step = peak.step(far);
            int floor = Mth.floor(step.at().y);
            for (double across = -WIDE; across <= WIDE; across += 0.5) {
                BlockPos at = BlockPos.containing(step.at().add(step.side().scale(across))).atY(floor);
                Spot spot = new Spot(at, step.at().y - floor >= 0.5, far, Vec3.atCenterOf(at).subtract(step.at()).horizontalDistance());
                spots.merge(ChunkPos.asLong(at.getX(), at.getZ()), spot, (one, other) -> other.away() < one.away() ? other : one);
            }
        }
        spots.values().stream().filter(spot -> spot.far() >= start && spot.far() < end).forEach(this::tread);
    }

    private void tread(Spot spot) {
        BlockPos at = spot.at();
        sketch.set(at, trodden(at));
        sketch.set(at.above(), spot.half() ? Works.mix(at, 3) == 0 ? Blocks.ANDESITE_SLAB : Blocks.COBBLESTONE_SLAB : Blocks.AIR);
        for (int up = 2; up <= CLEARED; up++) {
            sketch.set(at.above(up), Blocks.AIR);
        }
        for (int down = 1; down <= HELD_UP && open(at.below(down)); down++) {
            sketch.set(at.below(down), rock(at.below(down)));
        }
    }

    private boolean open(BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty() || Works.woody(level.getBlockState(at));
    }

    private static Set<Long> trod(Peak peak) {
        Set<Long> columns = new HashSet<>();
        for (double far = 0; far < peak.length(); far += 0.5) {
            Vec3 on = peak.step(far).at();
            BlockPos.betweenClosedStream(BlockPos.containing(on).offset(-1, 0, -1), BlockPos.containing(on).offset(1, 0, 1)).filter(at -> Vec3.atCenterOf(at).subtract(on).horizontalDistance() < FREE).forEach(at -> columns.add(ChunkPos.asLong(at.getX(), at.getZ())));
        }
        return columns;
    }

    private boolean free(BlockPos at) {
        return !trod.contains(ChunkPos.asLong(at.getX(), at.getZ()));
    }

    private void lee(Peak.Step step, int count) {
        if (peak.windy(step.at()) <= 0) {
            return;
        }
        Vec3 wind = peak.wind(0);
        boolean along = Math.abs(wind.dot(step.along())) > 0.75;
        Vec3 out = along ? step.side().scale(count % 2 == 0 ? 1 : -1) : step.side().scale(-Math.signum(step.side().dot(wind)));
        Vec3 middle = step.at().add(out.scale(along ? 1 : BESIDE));
        Vec3 wide = along ? step.side() : step.along();
        int floor = Mth.floor(step.at().y);
        for (int each = along ? 0 : -1; each <= 1; each++) {
            for (int deep = 0; deep <= (along ? 0 : 1); deep++) {
                BlockPos at = BlockPos.containing(middle.add(wide.scale(along ? each * Math.signum(out.dot(wide)) : each)).add(out.scale(deep))).atY(floor);
                if (!free(at)) {
                    continue;
                }
                int high = 3 - Math.abs(each) * Works.mix(at, 2) - deep;
                for (int up = -2; up <= high; up++) {
                    sketch.set(at.above(up), up == high && Works.mix(at, 3) == 0 ? Blocks.COBBLESTONE_WALL : rock(at.above(up)));
                }
                for (int down = 3; down <= HELD_UP && open(at.below(down)); down++) {
                    sketch.set(at.below(down), rock(at.below(down)));
                }
            }
        }
    }

    private void flag(Peak.Step step, int count) {
        BlockPos foot = BlockPos.containing(step.at().add(step.side().scale(count % 2 == 0 ? BESIDE : -BESIDE))).atY(Mth.floor(step.at().y));
        if (!free(foot)) {
            return;
        }
        for (int down = 0; down <= HELD_UP && open(foot.below(down)); down++) {
            sketch.set(foot.below(down), rock(foot.below(down)));
        }
        sketch.set(foot, Blocks.COBBLESTONE);
        for (int up = 1; up <= 2; up++) {
            sketch.set(foot.above(up), Blocks.SPRUCE_FENCE);
        }
        sketch.set(foot.above(3), Things.WIND_FLAG.get().defaultBlockState().setValue(WindFlagBlock.CLOTH, Works.mix(foot, WindFlagBlock.CLOTHS)));
    }

    static int part(Peak peak, int cave) {
        return (int) (CAVES[cave] * peak.length() / PART);
    }

    static Cave cave(ServerLevel level, Peak peak, int which) {
        Peak.Step step = peak.step(CAVES[which] * peak.length());
        Vec3 side = step.side();
        Vec3 left = step.at().add(side.scale(CAVE_OUT + 3));
        Vec3 right = step.at().subtract(side.scale(CAVE_OUT + 3));
        Land land = new Land(level);
        Vec3 out = land.surface(left) >= land.surface(right) ? side : side.scale(-1);
        return new Cave(BlockPos.containing(step.at().add(out.scale(CAVE_OUT))).atY(Mth.floor(step.at().y)), Direction.getNearest(-out.x, 0, -out.z));
    }

    private void cave(Cave cave, boolean lived) {
        BlockPos middle = cave.middle();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-STRAIGHT, -2, -STRAIGHT), middle.offset(STRAIGHT, STRAIGHT, STRAIGHT))) {
            double away = Math.sqrt(Math.pow(at.getX() - middle.getX(), 2) + Math.pow(at.getZ() - middle.getZ(), 2) + Math.pow((at.getY() - middle.getY() - 1) * 1.4, 2)) + Works.mix(at, 3) * 0.3;
            if (at.getY() > middle.getY() && away < 4.6) {
                sketch.set(at, Blocks.AIR);
            } else if (away < 7 && (open(at) || at.getY() <= middle.getY())) {
                sketch.set(at, rock(at));
            }
        }
        furnish(new Frame(middle, cave.mouth()), lived);
    }

    private void passage(Cave cave, Peak.Step step) {
        BlockPos middle = cave.middle();
        Vec3 from = Vec3.atBottomCenterOf(middle);
        Vec3 to = new Vec3(step.at().x, middle.getY(), step.at().z);
        Vec3 way = to.subtract(from).normalize();
        double length = from.distanceTo(to);
        for (double far = 2; far <= length - 1; far += 0.5) {
            for (double across = -1; across <= 1; across += 0.5) {
                BlockPos at = BlockPos.containing(from.add(way.scale(far)).add(-way.z * across, 0, way.x * across));
                sketch.set(at, trodden(at));
                for (int up = 1; up <= (Math.abs(across) < 0.75 ? 3 : 2); up++) {
                    sketch.set(at.above(up), Blocks.AIR);
                }
                for (int down = 1; down <= HELD_UP && open(at.below(down)); down++) {
                    sketch.set(at.below(down), rock(at.below(down)));
                }
            }
        }
    }

    private void furnish(Frame frame, boolean lived) {
        sketch.set(frame.at(0, 1, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        sketch.set(frame.at(2, 1, -2), Blocks.HAY_BLOCK);
        sketch.set(frame.at(3, 1, -1), Blocks.HAY_BLOCK.defaultBlockState());
        sketch.set(frame.at(2, 1, -1), Blocks.GRAY_CARPET);
        sketch.set(frame.at(-2, 1, -2), Blocks.BARREL);
        if (lived) {
            sketch.set(frame.at(-3, 1, -1), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
            sketch.set(frame.at(1, 1, -2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()));
        } else {
            sketch.set(frame.at(-3, 1, 0), Blocks.COBWEB);
            sketch.set(frame.at(-2, 2, -2), Blocks.SKELETON_SKULL);
        }
    }

    static void stock(ServerLevel level, Peak peak, int part) {
        for (int each = 0; each < CAVES.length; each++) {
            if (part(peak, each) == part) {
                Cave cave = cave(level, peak, each);
                boolean lived = each == 0;
                if (level.getBlockEntity(new Frame(cave.middle(), cave.mouth()).at(-2, 1, -2)) instanceof BarrelBlockEntity barrel) {
                    barrel.setItem(10, new ItemStack(Items.BREAD, lived ? 1 : 5));
                    barrel.setItem(12, new ItemStack(lived ? Items.POTATO : Items.TORCH, lived ? 3 : 8));
                    barrel.setItem(15, new ItemStack(lived ? Items.PAPER : Items.COAL, lived ? 1 : 6));
                }
            }
        }
    }

    static Vec3 bed(Cave cave) {
        return Vec3.atBottomCenterOf(new Frame(cave.middle(), cave.mouth()).at(1, 1, -1));
    }
}
