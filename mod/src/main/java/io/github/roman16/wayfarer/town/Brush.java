package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

final class Brush {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int MIX_SHIFT = 16;

    private final Canvas canvas;
    private final BlockPos origin;
    private final Rotation turn;

    private record Canvas(WorldGenLevel level, BoundingBox clip, Town.Site site, Map<BlockPos, BlockState> blocks, Map<BlockPos, String> loot, Map<BlockPos, String[]> signs) {}

    Brush(WorldGenLevel level, BoundingBox clip, Town.Site site) {
        this(new Canvas(level, clip, site, new HashMap<>(), new HashMap<>(), new HashMap<>()), site.middle(), site.turn());
    }

    private Brush(Canvas canvas, BlockPos origin, Rotation turn) {
        this.canvas = canvas;
        this.origin = origin;
        this.turn = turn;
    }

    Brush moved(int x, int y, int z) {
        return new Brush(canvas, at(x, y, z), turn);
    }

    Brush turned(Rotation by) {
        return new Brush(canvas, origin, turn.getRotated(by));
    }

    BlockPos at(int x, int y, int z) {
        return origin.offset(new BlockPos(x, y, z).rotate(turn));
    }

    static int mix(int x, int y, int z, int kinds) {
        return Math.floorMod(Mth.murmurHash3Mixer(new BlockPos(x, y, z).hashCode()) >> MIX_SHIFT, kinds);
    }

    boolean inside(int x, int z) {
        return canvas.clip().isInside(at(x, 0, z).atY(canvas.clip().minY()));
    }

    private boolean holds(BlockPos at) {
        return canvas.clip().isInside(at);
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    void set(int x, int y, int z, BlockState state) {
        BlockPos at = at(x, y, z);
        if (holds(at)) {
            canvas.blocks().put(at, state.rotate(canvas.level(), at, turn));
        }
    }

    void solid(int x, int y, int z, Block rock) {
        BlockPos at = at(x, y, z);
        if (holds(at) && !canvas.level().getBlockState(at).isSolidRender(canvas.level(), at)) {
            canvas.blocks().put(at, rock.defaultBlockState());
        }
    }

    void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                    set(x, y, z, block);
                }
            }
        }
    }

    void lamp(int x, int y, int z, boolean hanging) {
        BlockState lamp = Things.DIGGERS_LAMP.get().defaultBlockState().setValue(LanternBlock.HANGING, hanging);
        set(x, y, z, lamp.setValue(DiggersLampBlock.LIGHT, Town.hung(canvas.site(), at(x, y, z))));
    }

    void held(int x, int y, int z, BlockState container, String loot) {
        set(x, y, z, container);
        canvas.loot().put(at(x, y, z), loot);
    }

    void sign(int x, int y, int z, BlockState sign, String... lines) {
        set(x, y, z, sign);
        canvas.signs().put(at(x, y, z), lines);
    }

    private static boolean joins(BlockState state) {
        return state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS) || state.getBlock() instanceof IronBarsBlock || state.getBlock() instanceof StairBlock;
    }

    void finish() {
        WorldGenLevel level = canvas.level();
        canvas.blocks().entrySet().removeIf(painted -> level.getBlockState(painted.getKey()).is(painted.getValue().getBlock()) && painted.getValue().getBlock() != Blocks.WATER && level instanceof ServerLevel);
        canvas.blocks().forEach((at, state) -> level.setBlock(at, state, FLAGS));
        canvas.blocks().forEach((at, state) -> {
            if (joins(state) && level instanceof ServerLevel) {
                level.setBlock(at, Block.updateFromNeighbourShapes(state, level, at), FLAGS);
            } else if (joins(state)) {
                level.getChunk(at).markPosForPostprocessing(at);
            }
            if (canvas.loot().containsKey(at) && state.hasBlockEntity()) {
                RandomizableContainer.setBlockEntityLootTable(level, RandomSource.create(at.asLong()), at, ResourceKey.create(Registries.LOOT_TABLE, Wayfarer.id("town/" + canvas.loot().get(at))));
            }
            if (canvas.signs().containsKey(at)) {
                Boards.write(level, at, canvas.signs().get(at));
            }
        });
    }

    static Block rock(int x, int y, int z) {
        int mix = mix(x, y, z, 12);
        return mix < 2 ? Blocks.ANDESITE : mix < 4 ? Blocks.COBBLESTONE : Blocks.STONE;
    }

    static Block deep(int x, int y, int z) {
        int mix = mix(x, y, z, 12);
        return mix < 3 ? Blocks.TUFF : mix < 6 ? Blocks.COBBLED_DEEPSLATE : mix == 6 ? Blocks.CRACKED_DEEPSLATE_BRICKS : mix < 9 ? Blocks.DEEPSLATE_BRICKS : Blocks.DEEPSLATE;
    }
}
