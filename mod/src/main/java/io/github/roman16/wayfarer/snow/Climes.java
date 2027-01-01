package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Wayfarer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

final class Climes {
    private static final int CHUNK = 16;
    private static final int GLEN_BLOCKS = 48;
    private static final int GLEN_DOWN = 16;
    private static final int GLEN_UP = 48;
    private static final int LAKE_BLOCKS = 40;
    private static final int LAKE_DOWN = 64;
    private static final int LAKE_UP = 15;

    private Climes() {}

    static void glen(ServerLevel level, Tarn tarn, boolean green) {
        fill(level, tarn.glen(), GLEN_BLOCKS, GLEN_DOWN, GLEN_UP, green ? "green_valley" : "snowed_in_valley");
    }

    static void lake(ServerLevel level, Tarn tarn) {
        fill(level, tarn.lake(), LAKE_BLOCKS, LAKE_DOWN, LAKE_UP, "frozen_lake");
    }

    private static void fill(ServerLevel level, BlockPos middle, int reach, int down, int up, String biome) {
        Holder<Biome> to = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(ResourceKey.create(Registries.BIOME, Wayfarer.id(biome)));
        BoundingBox round = new BoundingBox(middle.getX() - reach, middle.getY() - down, middle.getZ() - reach, middle.getX() + reach, middle.getY() + up, middle.getZ() + reach);
        BiomeResolver resolver = (x, y, z, sampler) -> {
            BlockPos at = new BlockPos(QuartPos.toBlock(x), QuartPos.toBlock(y), QuartPos.toBlock(z));
            boolean inside = round.isInside(at) && Math.hypot(at.getX() - middle.getX(), at.getZ() - middle.getZ()) <= reach;
            return inside ? to : level.getChunk(at.getX() >> 4, at.getZ() >> 4).getNoiseBiome(x, y, z);
        };
        List<ChunkAccess> chunks = new ArrayList<>();
        ChunkPos.rangeClosed(new ChunkPos(middle), reach / CHUNK + 1).forEach(at -> {
            LevelChunk chunk = level.getChunk(at.x, at.z);
            chunk.fillBiomesFromNoise(resolver, level.getChunkSource().randomState().sampler());
            chunk.setUnsaved(true);
            chunks.add(chunk);
        });
        level.getChunkSource().chunkMap.resendBiomesForChunks(chunks);
    }
}
