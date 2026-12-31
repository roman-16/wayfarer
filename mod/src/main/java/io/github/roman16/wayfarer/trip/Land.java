package io.github.roman16.wayfarer.trip;

import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

public final class Land {
    static final List<TagKey<Biome>> OPEN = List.of(Tags.Biomes.IS_BADLANDS, Tags.Biomes.IS_PLAINS, Tags.Biomes.IS_SAVANNA, Tags.Biomes.IS_SPARSE_VEGETATION);
    static final List<TagKey<Biome>> WOODED = List.of(BiomeTags.IS_FOREST, BiomeTags.IS_JUNGLE, BiomeTags.IS_TAIGA, Tags.Biomes.IS_DENSE_VEGETATION, Tags.Biomes.IS_SWAMP);
    private static final int CELL = 8;
    private static final int BIOME_HEIGHT = 64;

    private final ChunkGenerator generator;
    private final LevelHeightAccessor height;
    private final RandomState random;
    private final Map<Long, Integer> floors = new ConcurrentHashMap<>();
    private final Map<Long, Integer> surfaces = new ConcurrentHashMap<>();

    public Land(ServerLevel level) {
        this.generator = level.getChunkSource().getGenerator();
        this.height = LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight());
        this.random = level.getChunkSource().randomState();
    }

    public int seaLevel() {
        return generator.getSeaLevel();
    }

    public int surface(int x, int z) {
        int cellX = Math.floorDiv(x, CELL) * CELL;
        int cellZ = Math.floorDiv(z, CELL) * CELL;
        return surfaces.computeIfAbsent(BlockPos.asLong(cellX, 0, cellZ),
                key -> generator.getBaseHeight(cellX, cellZ, Heightmap.Types.WORLD_SURFACE_WG, height, random) - 1);
    }

    public int surface(Vec3 at) {
        return surface((int) Math.round(at.x), (int) Math.round(at.z));
    }

    public int floor(int x, int z) {
        int cellX = Math.floorDiv(x, CELL) * CELL;
        int cellZ = Math.floorDiv(z, CELL) * CELL;
        return floors.computeIfAbsent(BlockPos.asLong(cellX, 0, cellZ),
                key -> generator.getBaseHeight(cellX, cellZ, Heightmap.Types.OCEAN_FLOOR_WG, height, random) - 1);
    }

    public boolean wet(int x, int z) {
        return floor(x, z) < surface(x, z);
    }

    public boolean wet(Vec3 at) {
        return wet((int) Math.round(at.x), (int) Math.round(at.z));
    }

    public Holder<Biome> biome(int x, int z) {
        Climate.TargetPoint climate = random.sampler().sample(QuartPos.fromBlock(x), QuartPos.fromBlock(BIOME_HEIGHT), QuartPos.fromBlock(z));
        return generator.getBiomeSource() instanceof MultiNoiseBiomeSource lands
                ? lands.getNoiseBiome(new Climate.TargetPoint(climate.temperature(), climate.humidity(), climate.continentalness(), climate.erosion(), 0, climate.weirdness()))
                : generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(BIOME_HEIGHT), QuartPos.fromBlock(z), random.sampler());
    }

    Holder<Biome> below(int x, int y, int z) {
        return generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), random.sampler());
    }

    public boolean open(int x, int z) {
        Holder<Biome> biome = biome(x, z);
        return OPEN.stream().anyMatch(biome::is);
    }

    public boolean wooded(int x, int z) {
        Holder<Biome> biome = biome(x, z);
        return WOODED.stream().anyMatch(biome::is);
    }

    public boolean sea(int x, int z) {
        Holder<Biome> biome = biome(x, z);
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN);
    }

    private static List<BlockPos> cells(int x, int z, int half) {
        List<BlockPos> cells = new ArrayList<>();
        for (int dx = -half; dx <= half; dx += CELL) {
            for (int dz = -half; dz <= half; dz += CELL) {
                cells.add(new BlockPos(x + dx, 0, z + dz));
            }
        }
        return cells;
    }

    public int spread(int x, int z, int half) {
        IntSummaryStatistics heights = cells(x, z, half).parallelStream().mapToInt(cell -> surface(cell.getX(), cell.getZ())).summaryStatistics();
        return heights.getMax() - heights.getMin();
    }

    public int lowest(int x, int z, int half) {
        return cells(x, z, half).parallelStream().mapToInt(cell -> surface(cell.getX(), cell.getZ())).min().orElse(seaLevel());
    }

    public boolean dry(int x, int z, int half) {
        return cells(x, z, half).parallelStream().noneMatch(cell -> wet(cell.getX(), cell.getZ()));
    }

    public static BlockPos ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (at.getY() > level.getMinBuildHeight() && passes(level.getBlockState(at))) {
            at.move(0, -1, 0);
        }
        return at.immutable();
    }

    public static boolean loaded(ServerLevel level, BlockPos at, int blocks) {
        for (int x = SectionPos.blockToSectionCoord(at.getX() - blocks); x <= SectionPos.blockToSectionCoord(at.getX() + blocks); x++) {
            for (int z = SectionPos.blockToSectionCoord(at.getZ() - blocks); z <= SectionPos.blockToSectionCoord(at.getZ() + blocks); z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean passes(BlockState state) {
        return state.isAir() || state.is(BlockTags.LOGS) || state.getBlock() instanceof LeavesBlock || state.canBeReplaced() && state.getFluidState().isEmpty();
    }
}
