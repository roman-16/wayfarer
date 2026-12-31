package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

final class Huts {
    private static final int BACK = 3;
    private static final int FRONT = 2;
    private static final int LOOK_BLOCKS = 36;
    private static final int POND_FAR = 12;
    private static final int POND_NEAR = 4;
    private static final int WIDE = 3;

    private Huts() {}

    private record Look(Block sail, Block stripe, Block wall, Block patch, Block post, Block door, Block bed) {
        static Look of(Family family) {
            return switch (family) {
                case BUILDERS -> new Look(Blocks.WHITE_WOOL, Blocks.BROWN_WOOL, Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.OAK_DOOR, Blocks.BROWN_BED);
                case CHILDS -> new Look(Blocks.WHITE_WOOL, Blocks.LIGHT_BLUE_WOOL, Blocks.SPRUCE_PLANKS, Blocks.OAK_PLANKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_DOOR, Blocks.BLUE_BED);
                case HERS -> new Look(Blocks.RED_WOOL, Blocks.WHITE_WOOL, Blocks.MANGROVE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.STRIPPED_OAK_LOG, Blocks.SPRUCE_DOOR, Blocks.CYAN_BED);
                case TWINS -> new Look(Blocks.LIGHT_GRAY_WOOL, Blocks.BLUE_WOOL, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_LOG, Blocks.DARK_OAK_DOOR, Blocks.RED_BED);
            };
        }
    }

    static boolean natural(BlockState state) {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS)
                || state.is(Blocks.GRAVEL) || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.SANDSTONE) || state.is(Blocks.CLAY) || state.is(Blocks.SPRUCE_FENCE) || state.is(Blocks.DIRT_PATH) || state.is(BlockTags.SNOW);
    }

    static boolean free(ServerLevel level, BlockPos plot) {
        for (int dx = -WIDE - 1; dx <= WIDE + 1; dx++) {
            for (int dz = -WIDE - 1; dz <= WIDE + 1; dz++) {
                BlockPos ground = Land.ground(level, plot.getX() + dx, plot.getZ() + dz);
                for (int up = 0; up <= 3; up++) {
                    if (!natural(level.getBlockState(ground.above(up)))) {
                        return false;
                    }
                }
                if (!level.getFluidState(ground).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    static BlockPos elsewhere(ServerLevel level, Coast coast, Hollow hollow) {
        List<BlockPos> spots = new ArrayList<>();
        for (int dx = -LOOK_BLOCKS; dx <= LOOK_BLOCKS; dx += 4) {
            for (int dz = -LOOK_BLOCKS; dz <= LOOK_BLOCKS; dz += 4) {
                BlockPos at = hollow.cliff().offset(dx, 0, dz);
                boolean taken = List.of(Family.values()).stream().flatMap(family -> coast.home(family).stream()).anyMatch(home -> Math.hypot(home.door().getX() - at.getX(), home.door().getZ() - at.getZ()) < WIDE * 4);
                if (Math.hypot(dx, dz) > WIDE * 3 && !taken) {
                    spots.add(Land.ground(level, at.getX(), at.getZ()));
                }
            }
        }
        return spots.stream().filter(at -> free(level, at)).min(Comparator.comparingDouble(at -> at.distSqr(hollow.cliff()))).orElse(spots.getFirst());
    }

    static Coast.Home raise(ServerLevel level, BlockPos plot, BlockPos towards, Family family) {
        Look look = Look.of(family);
        Direction front = Direction.getNearest(towards.getX() - plot.getX(), 0, towards.getZ() - plot.getZ());
        BlockPos middle = Land.ground(level, plot.getX(), plot.getZ()).above();
        BlockPos before = middle.relative(front, FRONT + 2);
        int sill = Math.max(middle.getY() - 1, Math.min(middle.getY() + 1, Land.ground(level, before.getX(), before.getZ()).getY() + 1));
        Frame frame = new Frame(middle.atY(sill), front);
        Sketch sketch = new Sketch();
        for (int dx = -Harbour.PLOT_LONG; dx <= Harbour.PLOT_LONG; dx++) {
            for (int dz = -Harbour.PLOT_LONG; dz <= Harbour.PLOT_LONG; dz++) {
                BlockPos at = Land.ground(level, plot.getX() + dx, plot.getZ() + dz).above();
                if (level.getBlockState(at).is(Blocks.SPRUCE_FENCE)) {
                    sketch.set(at, Blocks.AIR);
                }
            }
        }
        for (int right = -WIDE; right <= WIDE; right++) {
            for (int out = -BACK; out <= FRONT; out++) {
                floor(level, sketch, frame, look, right, out);
            }
        }
        roof(sketch, frame, look);
        for (int bed = 0; bed < family.beds(); bed++) {
            sketch.bed(frame.at(bed == 2 ? 0 : bed * 4 - 2, 0, -1), frame.back(), bed == 1 && family == Family.TWINS ? Blocks.BLUE_BED : look.bed());
        }
        sketch.door(frame.at(0, 0, FRONT), front, look.door());
        sketch.set(frame.at(2, 0, 1), Blocks.BARREL);
        sketch.set(frame.at(-2, 0, 1), family == Family.BUILDERS ? Blocks.CRAFTING_TABLE : family == Family.CHILDS ? Blocks.LOOM : Blocks.DECORATED_POT);
        sketch.set(frame.at(0, 2, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        BlockPos beside = Land.ground(level, frame.at(WIDE + 1, 0, 0).getX(), frame.at(WIDE + 1, 0, 0).getZ()).above();
        sketch.set(beside, look.post().defaultBlockState().setValue(RotatedPillarBlock.AXIS, front.getAxis()));
        sketch.raise(level, Integer.MAX_VALUE);
        List<BlockPos> beds = new ArrayList<>();
        for (int bed = 0; bed < family.beds(); bed++) {
            beds.add(frame.at(bed == 2 ? 0 : bed * 4 - 2, 0, -2));
        }
        return new Coast.Home(frame.at(0, 0, FRONT), front, beds, true);
    }

    private static void floor(ServerLevel level, Sketch sketch, Frame frame, Look look, int right, int out) {
        BlockPos foot = frame.at(right, 0, out);
        boolean corner = Math.abs(right) == WIDE && (out == -BACK || out == FRONT);
        boolean wall = Math.abs(right) == WIDE || out == -BACK || out == FRONT;
        sketch.set(foot.below(), wall ? Blocks.COBBLESTONE : look.patch());
        for (BlockPos under = foot.below(2); under.getY() > foot.getY() - 8 && (level.getBlockState(under).canBeReplaced() || level.isEmptyBlock(under)); under = under.below()) {
            sketch.set(under, Blocks.COBBLESTONE);
        }
        for (int up = 0; up <= WIDE + 3; up++) {
            boolean window = up == 1 && (Math.abs(right) == WIDE && out == 0 || out == FRONT && Math.abs(right) == 2);
            boolean gable = (out == -BACK || out == FRONT) && up >= 2 && up < 2 + WIDE - Math.abs(right);
            BlockState state = Blocks.AIR.defaultBlockState();
            if (wall && up < 2 || gable) {
                state = (corner ? look.post() : window ? Blocks.GLASS_PANE : Works.mix(foot.above(up), 4) == 0 ? look.patch() : look.wall()).defaultBlockState();
            }
            sketch.set(foot.above(up), state);
        }
    }

    private static void roof(Sketch sketch, Frame frame, Look look) {
        for (int out = -BACK - 1; out <= FRONT + 1; out++) {
            for (int right = -WIDE - 1; right <= WIDE + 1; right++) {
                int up = 2 + WIDE - Math.abs(right);
                Block cloth = Math.floorMod(out, 3) == 0 ? look.stripe() : look.sail();
                sketch.set(frame.at(right, up, out), cloth);
            }
        }
        for (int out = -BACK - 1; out <= FRONT + 1; out++) {
            sketch.set(frame.at(0, 3 + WIDE, out), look.post().defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.front().getAxis()));
        }
    }

    static Optional<BlockPos> pond(ServerLevel level, Hollow hollow, BlockPos home) {
        List<BlockPos> spots = new ArrayList<>();
        for (int dx = -POND_FAR; dx <= POND_FAR; dx++) {
            for (int dz = -POND_FAR; dz <= POND_FAR; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) >= POND_NEAR) {
                    spots.add(Land.ground(level, home.getX() + dx, home.getZ() + dz));
                }
            }
        }
        Optional<BlockPos> found = spots.stream().filter(at -> hollow.along(at.getX(), at.getZ()) > hollow.length() + POND_NEAR || Math.abs(hollow.aside(at.getX(), at.getZ())) > POND_NEAR).filter(at -> flat(level, at)).min(Comparator.comparingDouble(at -> at.distSqr(home)));
        found.ifPresent(at -> {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean water = Math.abs(dx) < 2 && Math.abs(dz) < 2;
                    boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                    BlockPos top = at.offset(dx, 0, dz);
                    level.setBlock(top.above(), Blocks.AIR.defaultBlockState(), Works.FLAGS);
                    for (int down = 0; down < 2 && water; down++) {
                        level.setBlock(top.below(down), Blocks.WATER.defaultBlockState(), Works.FLAGS);
                    }
                    if (water) {
                        level.setBlock(top.below(2), Blocks.CLAY.defaultBlockState(), Works.FLAGS);
                    } else if (!corner) {
                        level.setBlock(top, (Works.mix(top, 3) == 0 ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT).defaultBlockState(), Works.FLAGS);
                        level.setBlock(top.below(), Blocks.DIRT.defaultBlockState(), Works.FLAGS);
                    }
                }
            }
        });
        return found;
    }

    private static boolean flat(ServerLevel level, BlockPos at) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos ground = Land.ground(level, at.getX() + dx, at.getZ() + dz);
                if (ground.getY() != at.getY() || !natural(level.getBlockState(ground)) || !natural(level.getBlockState(ground.above())) || level.getBlockState(ground.above()).is(BlockTags.LOGS)
                        || !level.getFluidState(ground).isEmpty() || !level.getBlockState(ground.below(2)).isFaceSturdy(level, ground.below(2), Direction.UP)) {
                    return false;
                }
            }
        }
        return true;
    }
}
