package io.github.roman16.wayfarer.desert;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

public final class Inside extends ChunkGenerator {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, Wayfarer.id("worm"));
    public static final int CALM_TO = 16;
    public static final int LAKE_FROM = 78;
    public static final int LONG = 156;
    public static final int MOUTH_TO = 4;
    public static final int WAGON_FROM = 37;
    public static final int WAGON_TO = 67;
    public static final MapCodec<Inside> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(inside -> inside.biomeSource)).apply(instance, Inside::new));
    static final int LAKE_TO = 114;
    static final int WAGON = 48;
    static final int WOUND = 145;
    private static final double SHELL = 6;
    private static final int BOTTOM = 40;
    private static final int CHUNK = 16;
    private static final int HIGH = 128;
    private static final int RIB_EVERY = 11;
    private static final int TOP = 104;
    private static final int WIDE = 40;

    public Inside(BiomeSource biomes) {
        super(biomes);
    }

    private static double room(double x, double at, double wide) {
        return Math.pow(Math.max(0, 1 - Math.pow((x - at) / wide, 2)), 0.7);
    }

    static double middleY(double x) {
        return 72 + 3 * Math.sin(x / 19) - x * 0.06;
    }

    static double middleZ(double x) {
        return 9 * Math.sin(x / 27);
    }

    static double radius(double x) {
        double rooms = Math.max(room(x, 52, 17) * 6, Math.max(room(x, 96, 20) * 5, room(x, 142, 15) * 6));
        double ends = Math.min(1, Math.min((x + 4) / 8, (LONG - x) / 9.0));
        return (6 + rooms + 0.6 * Math.sin(x / 2.1)) * Math.sqrt(Math.max(0, ends));
    }

    private static double lumps(double x, double y, double z) {
        return Math.sin(x * 0.71 + y * 0.33) * Math.sin(y * 0.57 - z * 0.41) * Math.sin(z * 0.63 + x * 0.21);
    }

    static int floor(int x, int z) {
        return (int) Math.floor(middleY(x) - radius(x) * 0.62 + 0.6 * lumps(x * 2, 7, z * 2));
    }

    static int water() {
        return (int) Math.floor(middleY((LAKE_FROM + LAKE_TO) / 2.0) - radius((LAKE_FROM + LAKE_TO) / 2.0) * 0.62) + 1;
    }

    static boolean hollow(int x, int y, int z) {
        double dy = y - middleY(x);
        double dz = z - middleZ(x);
        double radius = radius(x);
        return radius > 1 && Math.hypot(dy, dz) + 0.8 * lumps(x, y, z) < radius && y > floor(x, z);
    }

    private static boolean stone(int x, int z) {
        double line = middleZ(x) + 3.5 * Math.sin(x * 0.4);
        return Math.floorMod(x, 4) < 2 && Math.abs(z - line) < 1.2;
    }

    static BlockPos arrival() {
        return new BlockPos(10, floor(10, (int) Math.round(middleZ(10))) + 1, (int) Math.round(middleZ(10)));
    }

    static BlockPos wagon() {
        int z = (int) Math.round(middleZ(WAGON)) + 3;
        return new BlockPos(WAGON, floor(WAGON, z - 3) + 1, z);
    }

    static BlockPos shard() {
        int z = (int) Math.round(middleZ(WOUND));
        return new BlockPos(WOUND, floor(WOUND, z) + 3, z);
    }

    private static BlockState at(int x, int y, int z) {
        double dy = y - middleY(x);
        double dz = z - middleZ(x);
        double radius = radius(x);
        double angle = Math.atan2(dz, dy);
        double out = Math.hypot(dy, dz) + 0.8 * lumps(x, y, z);
        if (x < -10 || x > LONG + 10 || out > radius + SHELL) {
            return Blocks.AIR.defaultBlockState();
        }
        if (new BlockPos(x, y, z).equals(shard())) {
            return Things.DESERT_SHARD.get().defaultBlockState();
        }
        boolean mound = Math.pow((x - WOUND) / 3.2, 2) + Math.pow((y - shard().getY() + 2.6) / 2.4, 2) + Math.pow((z - shard().getZ()) / 3.2, 2) < 1;
        if (hollow(x, y, z) && !mound) {
            double thick = Math.abs(angle) > 1.5 ? 3 : Math.max(1, 2.2 - Math.abs(angle) * 0.35);
            if (Math.floorMod(x, RIB_EVERY) < 2 && x > 6 && x < WOUND - 6 && out > radius - thick && Math.abs(angle) > 0.18) {
                return Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Math.abs(dy) > Math.abs(dz) * 1.2 ? Direction.Axis.Z : Direction.Axis.Y);
            }
            if (x > LAKE_FROM && x < LAKE_TO && y <= water()) {
                return stone(x, z) ? Blocks.BONE_BLOCK.defaultBlockState() : Blocks.WATER.defaultBlockState();
            }
            return Swallowed.at(x, y, z).orElse(Blocks.AIR.defaultBlockState());
        }
        double hurt = Math.sqrt(Math.pow(x - WOUND - 2, 2) + Math.pow(y - shard().getY(), 2) + dz * dz);
        double vein = Math.abs(Math.sin(angle * 2 + x * 0.05 + 0.9 * Math.sin(x * 0.13))) * Math.max(4, radius) / 2;
        boolean sore = hurt < 8 + 2.5 * lumps(x * 2, y * 2, z * 2);
        boolean thread = Math.abs(Math.sin(x * 0.9 + z * 0.5 + y * 0.4) + Math.sin(z * 1.1 - x * 0.3)) < 0.34;
        if (sore && (thread || hurt < 2.2) || out < radius + 1.6 && vein < 0.4 + x / 400.0) {
            return Things.FLESH_VEINED.get().defaultBlockState();
        }
        if (sore) {
            return Things.FLESH_PALE.get().defaultBlockState();
        }
        return (lumps(x, y, z) + 0.35 * Math.sin(x * 1.1) > 0.3 ? Things.FLESH_PALE : Things.FLESH).get().defaultBlockState();
    }

    private static CompoundTag holds(BlockState state, BlockPos at) {
        CompoundTag tag = new CompoundTag();
        BlockEntityType<?> type = ((EntityBlock) state.getBlock()).newBlockEntity(at, state).getType();
        tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).toString());
        tag.putInt("x", at.getX());
        tag.putInt("y", at.getY());
        tag.putInt("z", at.getZ());
        if (state.is(Blocks.BARREL)) {
            tag.putString("LootTable", Wayfarer.id("desert/wagon").toString());
        }
        return tag;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        if (minX < -CHUNK * 2 || minX > LONG + CHUNK || Math.abs(minZ + CHUNK / 2) > WIDE) {
            return CompletableFuture.completedFuture(chunk);
        }
        BlockPos.MutableBlockPos inChunk = new BlockPos.MutableBlockPos();
        for (int x = 0; x < CHUNK; x++) {
            for (int z = 0; z < CHUNK; z++) {
                for (int y = BOTTOM; y < TOP; y++) {
                    BlockState state = at(minX + x, y, minZ + z);
                    if (!state.isAir()) {
                        chunk.setBlockState(inChunk.set(x, y, z), state, false);
                        if (state.hasBlockEntity()) {
                            chunk.setBlockEntityNbt(holds(state, new BlockPos(minX + x, y, minZ + z)));
                        }
                    }
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {}

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structures, RandomState random, ChunkAccess chunk) {}

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {}

    @Override
    public int getGenDepth() {
        return HIGH;
    }

    @Override
    public int getSeaLevel() {
        return 0;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        return 0;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(0, new BlockState[0]);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos at) {}
}
