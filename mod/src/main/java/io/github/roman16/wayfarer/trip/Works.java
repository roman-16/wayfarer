package io.github.roman16.wayfarer.trip;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

public final class Works {
    public static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int CROWN = 3;
    private static final int FOOTING = 12;
    private static final int LONGEST_SLOPE = 16;
    private static final int MIX_SHIFT = 16;
    private static final int MOST_LOGS = 512;

    private Works() {}

    public static void set(ServerLevel level, BlockPos at, Block block) {
        set(level, at, block.defaultBlockState());
    }

    public static void set(ServerLevel level, BlockPos at, BlockState state) {
        level.setBlock(at, state, FLAGS);
    }

    public static int mix(BlockPos at, int kinds) {
        return Math.floorMod(Mth.murmurHash3Mixer(at.hashCode()) >> MIX_SHIFT, kinds);
    }

    public static void join(ServerLevel level, BlockPos at, BlockState state) {
        level.setBlock(at, Block.updateFromNeighbourShapes(state, level, at), Block.UPDATE_ALL);
    }

    static Rotation turn(Direction from, Direction to) {
        for (Rotation rotation : Rotation.values()) {
            if (rotation.rotate(from) == to) {
                return rotation;
            }
        }
        return Rotation.NONE;
    }

    static Optional<Placed> place(ServerLevel level, ResourceLocation template, BlockPos middle, int middleX, int middleZ, Rotation rotation) {
        Optional<StructureTemplate> found = level.getStructureManager().get(template);
        found.ifPresent(structure -> {
            StructurePlaceSettings settings = settings(rotation);
            BlockPos corner = middle.subtract(StructureTemplate.calculateRelativePosition(settings, new BlockPos(middleX, 0, middleZ)));
            structure.placeInWorld(level, corner, corner, settings, level.getRandom(), FLAGS);
        });
        return found.map(structure -> new Placed(middle.subtract(StructureTemplate.calculateRelativePosition(settings(rotation), new BlockPos(middleX, 0, middleZ))), rotation));
    }

    private static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setIgnoreEntities(true).addProcessor(JigsawReplacementProcessor.INSTANCE);
    }

    record Placed(BlockPos corner, Rotation rotation) {
        BlockPos at(int x, int y, int z) {
            return corner.offset(StructureTemplate.calculateRelativePosition(settings(rotation), new BlockPos(x, y, z)));
        }
    }

    public static void foot(ServerLevel level, BlockPos top, BlockState fill) {
        BlockPos.MutableBlockPos at = top.below().mutable();
        for (int depth = 0; depth < FOOTING && hollow(level.getBlockState(at)); depth++) {
            set(level, at, fill);
            at.move(Direction.DOWN);
        }
    }

    static void ease(ServerLevel level, BlockPos sill, Direction way, int half) {
        for (int across = -half; across <= half; across++) {
            int height = sill.getY();
            for (int step = 1; step <= LONGEST_SLOPE; step++) {
                BlockPos column = sill.relative(way, step).relative(way.getClockWise(), across);
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                height = Mth.clamp(ground.getY(), height - 1, height + 1);
                if (height == ground.getY() || !level.getFluidState(ground).isEmpty()) {
                    break;
                }
                BlockState top = level.getBlockState(ground);
                for (int y = ground.getY() + 1; y > height; y--) {
                    set(level, column.atY(y), Blocks.AIR);
                }
                for (int y = ground.getY(); y < height; y++) {
                    set(level, column.atY(y), Blocks.DIRT);
                }
                set(level, column.atY(height), top);
            }
        }
    }

    public static boolean hollow(BlockState state) {
        return state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || !state.getFluidState().isEmpty();
    }

    public static boolean woody(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(Blocks.BAMBOO) || state.is(Blocks.VINE);
    }

    public static void prune(ServerLevel level, BoundingBox around) {
        Map<BlockPos, Integer> held = new HashMap<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        List<BlockPos> leaves = new ArrayList<>();
        BlockPos.betweenClosedStream(around).forEach(at -> {
            BlockState state = level.getBlockState(at);
            if (state.is(BlockTags.LOGS)) {
                next.add(at.immutable());
                held.put(at.immutable(), 0);
            } else if (state.is(BlockTags.LEAVES) || state.is(Blocks.VINE)) {
                leaves.add(at.immutable());
            }
        });
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            int far = held.get(at) + 1;
            for (Direction way : Direction.values()) {
                BlockPos beside = at.relative(way);
                if (far < LeavesBlock.DECAY_DISTANCE && !held.containsKey(beside) && level.getBlockState(beside).is(BlockTags.LEAVES)) {
                    held.put(beside, far);
                    next.add(beside);
                }
            }
        }
        leaves.stream().filter(at -> level.getBlockState(at).is(BlockTags.LEAVES) && !held.containsKey(at)).forEach(at -> set(level, at, Blocks.AIR));
        leaves.stream().sorted(Comparator.comparingInt(at -> -at.getY())).filter(at -> level.getBlockState(at).is(Blocks.VINE) && !level.getBlockState(at).canSurvive(level, at)).forEach(at -> set(level, at, Blocks.AIR));
    }

    public static void clear(ServerLevel level, BlockPos feet, int radius, int tall) {
        Deque<BlockPos> felled = new ArrayDeque<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = 0; dx * dx + dz * dz <= radius * radius && dy < tall; dy++) {
                    BlockPos at = feet.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(at);
                    if (state.is(BlockTags.LOGS)) {
                        felled.add(at);
                    }
                    if (woody(state)) {
                        set(level, at, Blocks.AIR);
                    }
                }
            }
        }
        fell(level, felled);
    }

    public static void trample(ServerLevel level, BlockPos middle, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                BlockPos ground = Land.ground(level, middle.getX() + dx, middle.getZ() + dz);
                for (int up = 2; up >= 1; up--) {
                    BlockState plant = level.getBlockState(ground.above(up));
                    if ((plant.canBeReplaced() || plant.getBlock() instanceof BushBlock) && plant.getFluidState().isEmpty()) {
                        set(level, ground.above(up), Blocks.AIR);
                    }
                }
                if (level.getBlockState(ground).is(BlockTags.DIRT) && mix(ground, radius * radius) > dx * dx + dz * dz + radius) {
                    set(level, ground, Blocks.COARSE_DIRT);
                }
            }
        }
    }

    private static void fell(ServerLevel level, Deque<BlockPos> felled) {
        for (int each = 0; each < MOST_LOGS && !felled.isEmpty(); each++) {
            BlockPos log = felled.poll();
            for (BlockPos at : BlockPos.betweenClosed(log.offset(-CROWN, -1, -CROWN), log.offset(CROWN, CROWN, CROWN))) {
                BlockState state = level.getBlockState(at);
                boolean trunk = state.is(BlockTags.LOGS) && Math.max(Math.abs(at.getX() - log.getX()), Math.max(Math.abs(at.getY() - log.getY()), Math.abs(at.getZ() - log.getZ()))) <= 1;
                if (trunk) {
                    felled.add(at.immutable());
                }
                if (trunk || state.is(BlockTags.LEAVES)) {
                    set(level, at, Blocks.AIR);
                }
            }
        }
    }

    public static <T extends Entity> T spawn(ServerLevel level, EntityType<T> type, Vec3 at, float yaw, Consumer<T> ready) {
        T entity = type.create(level);
        if (entity == null) {
            throw new IllegalStateException(type + " cannot be made");
        }
        entity.moveTo(at.x, at.y, at.z, yaw, 0);
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(yaw);
        ready.accept(entity);
        level.addFreshEntity(entity);
        return entity;
    }
}
