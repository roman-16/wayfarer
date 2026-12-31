package io.github.roman16.wayfarer;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.region.RegionClimate;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class ShapeMaps {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int SEA_LEVEL = 63;
    private static final int STEP_BLOCKS = 64;
    private static final int DEEPEST_BLOCKS = 96;

    private ShapeMaps() {}

    @SubscribeEvent
    static void started(ServerStartedEvent event) {
        String seeds = System.getProperty(Wayfarer.MODID + ".shape", "");
        if (seeds.isBlank()) {
            return;
        }
        MinecraftServer server = event.getServer();
        Path folder = FMLPaths.GAMEDIR.get().resolve("../shape").normalize();
        try {
            Files.createDirectories(folder);
            for (String seed : seeds.split("[ ,]+")) {
                draw(server.overworld(), Long.parseLong(seed), folder);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            server.halt(false);
        }
    }

    private static void draw(ServerLevel level, long seed, Path folder) throws IOException {
        long started = System.nanoTime();
        NoiseBasedChunkGenerator generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        RandomState state = RandomState.create(generator.generatorSettings().value(), level.registryAccess().lookupOrThrow(Registries.NOISE), seed);
        int edge = Balance.get().world().edgeBlocks();
        int size = 2 * edge / STEP_BLOCKS;
        int[] floor = new int[size * size];
        int[] surface = new int[size * size];
        String[] names = new String[size * size];
        float[] warmth = new float[size * size];
        Map<String, AtomicLong> biomes = new ConcurrentHashMap<>();
        IntStream.range(0, size).parallel().forEach(row -> {
            for (int column = 0; column < size; column++) {
                int x = -edge + column * STEP_BLOCKS + STEP_BLOCKS / 2;
                int z = -edge + row * STEP_BLOCKS + STEP_BLOCKS / 2;
                int index = row * size + column;
                floor[index] = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
                surface[index] = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state);
                Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(Math.max(floor[index], SEA_LEVEL)),
                        QuartPos.fromBlock(z), state.sampler());
                names[index] = biome.unwrapKey().map(key -> key.location().getPath()).orElse("?");
                warmth[index] = biome.value().getBaseTemperature();
                if (floor[index] >= SEA_LEVEL) {
                    biomes.computeIfAbsent(biome.unwrapKey().map(key -> key.location().toString()).orElse("?"), key -> new AtomicLong()).incrementAndGet();
                }
            }
        });
        BufferedImage image = picture(floor, surface, warmth, size);
        List<Place> places = places(level, generator, state, seed);
        regions(seed, state, floor, names, size);
        places.forEach(place -> mark(image, (place.x() + edge) / STEP_BLOCKS, (place.z() + edge) / STEP_BLOCKS));
        ImageIO.write(image, "png", folder.resolve(seed + ".png").toFile());
        long land = Arrays.stream(floor).filter(height -> height >= SEA_LEVEL).count();
        double area = land * (double) STEP_BLOCKS * STEP_BLOCKS;
        double farthest = 0;
        for (int index = 0; index < floor.length; index++) {
            if (floor[index] >= SEA_LEVEL) {
                double x = -edge + (index % size) * STEP_BLOCKS + STEP_BLOCKS / 2.0;
                double z = -edge + (index / size) * STEP_BLOCKS + STEP_BLOCKS / 2.0;
                farthest = Math.max(farthest, Math.sqrt(x * x + z * z));
            }
        }
        long total = biomes.values().stream().mapToLong(AtomicLong::get).sum();
        String common = biomes.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue().get(), a.getValue().get())).limit(8)
                .map(entry -> String.format("%s %.0f%%", entry.getKey(), 100.0 * entry.getValue().get() / total)).collect(Collectors.joining(", "));
        LOGGER.info("shape {}: scale {}, land {} km² (a circle {} blocks across), farthest land {} blocks out, {} s; land biomes: {}", seed,
                String.format("%.3f", scale(state)), String.format("%.1f", area / 1e6), Math.round(2 * Math.sqrt(area / Math.PI)), Math.round(farthest),
                (System.nanoTime() - started) / 1_000_000_000, common);
        String kinds = places.stream().collect(Collectors.groupingBy(Place::kind, Collectors.counting())).entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).map(entry -> entry.getKey() + " " + entry.getValue()).collect(Collectors.joining(", "));
        LOGGER.info("shape {}: at most {} places stand on the land, one every {} blocks: {}", seed, places.size(),
                Math.round(Math.sqrt(area / Math.max(1, places.size()))), kinds);
    }

    private static void regions(long seed, RandomState state, int[] floor, String[] names, int size) {
        int edge = Balance.get().world().edgeBlocks();
        int radius = Balance.get().layout().regionBlocks();
        RegionClimate.of(state).orElseThrow().places().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            BlockPos middle = entry.getValue();
            Map<String, Integer> lands = new java.util.HashMap<>();
            int all = 0;
            int dry = 0;
            for (int index = 0; index < floor.length; index++) {
                int x = -edge + (index % size) * STEP_BLOCKS + STEP_BLOCKS / 2;
                int z = -edge + (index / size) * STEP_BLOCKS + STEP_BLOCKS / 2;
                if (Math.hypot(x - middle.getX(), z - middle.getZ()) <= radius) {
                    all++;
                    if (floor[index] >= SEA_LEVEL) {
                        dry++;
                        lands.merge(names[index], 1, Integer::sum);
                    }
                }
            }
            int land = Math.max(1, dry);
            LOGGER.info("shape {}: {} at {} {}, {} blocks out, {}% land: {}", seed, entry.getKey(), middle.getX(), middle.getZ(), Math.round(Math.hypot(middle.getX(), middle.getZ())), 100 * dry / all,
                    lands.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5).map(named -> named.getKey() + " " + 100 * named.getValue() / land + "%").collect(Collectors.joining(", ")));
        });
    }

    private record Place(String kind, int x, int z) {}

    private static List<Place> places(ServerLevel level, NoiseBasedChunkGenerator generator, RandomState state, long seed) {
        ChunkGeneratorStructureState structures = generator.createState(level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET), state, seed);
        int edge = SectionPos.blockToSectionCoord(Balance.get().world().edgeBlocks());
        List<Place> places = new ArrayList<>();
        for (Holder<StructureSet> set : structures.possibleStructureSets()) {
            List<Structure> surface = set.value().structures().stream().map(entry -> entry.structure().value())
                    .filter(structure -> structure.step() == GenerationStep.Decoration.SURFACE_STRUCTURES).toList();
            if (surface.isEmpty() || !(set.value().placement() instanceof RandomSpreadStructurePlacement spread)) {
                continue;
            }
            String kind = set.unwrapKey().map(key -> key.location().toString()).orElse("?");
            for (int x = -edge; x < edge; x += spread.spacing()) {
                for (int z = -edge; z < edge; z += spread.spacing()) {
                    ChunkPos chunk = spread.getPotentialStructureChunk(seed, x, z);
                    if (spread.isStructureChunk(structures, chunk.x, chunk.z) && fits(surface, level, generator, state, chunk)) {
                        places.add(new Place(kind, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()));
                    }
                }
            }
        }
        return places;
    }

    private static boolean fits(List<Structure> surface, ServerLevel level, NoiseBasedChunkGenerator generator, RandomState state, ChunkPos chunk) {
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int ground = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
        if (ground < SEA_LEVEL) {
            return false;
        }
        Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(ground), QuartPos.fromBlock(z), state.sampler());
        return surface.stream().anyMatch(structure -> structure.biomes().contains(biome));
    }

    private static double scale(RandomState state) {
        List<IslandShape> found = new ArrayList<>();
        state.router().continents().mapAll(new DensityFunction.Visitor() {
            @Override
            public DensityFunction apply(DensityFunction function) {
                if (function instanceof IslandShape shape) {
                    found.add(shape);
                }
                if (function instanceof DensityFunctions.HolderHolder holder && holder.function().value() instanceof IslandShape shape) {
                    found.add(shape);
                }
                return function;
            }
        });
        return found.isEmpty() ? Double.NaN : found.getFirst().sized().scale();
    }

    private static BufferedImage picture(int[] floor, int[] surface, float[] warmth, int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                int index = row * size + column;
                int ground = floor[index];
                int rgb;
                if (ground < SEA_LEVEL) {
                    double depth = Math.min(1, (SEA_LEVEL - ground) / (double) DEEPEST_BLOCKS);
                    rgb = mix(0x3e70a8, 0x0a1634, Math.sqrt(depth));
                } else if (surface[index] > ground) {
                    rgb = 0x4f8fc8;
                } else {
                    int west = floor[row * size + Math.max(0, column - 1)];
                    int north = floor[Math.max(0, row - 1) * size + column];
                    double shade = Math.max(0.55, Math.min(1.35, 1 + ((west - ground) + (north - ground)) * 0.04));
                    rgb = shaded(land(ground - SEA_LEVEL, warmth[index]), shade);
                }
                image.setRGB(column, row, rgb);
            }
        }
        return image;
    }

    private static void mark(BufferedImage image, int column, int row) {
        for (int x = column - 1; x <= column + 1; x++) {
            for (int y = row - 1; y <= row + 1; y++) {
                if (x >= 0 && y >= 0 && x < image.getWidth() && y < image.getHeight()) {
                    image.setRGB(x, y, x == column && y == row ? 0xe03020 : 0xffffff);
                }
            }
        }
    }

    private static int land(int height, float warmth) {
        int rgb;
        if (height < 3) {
            rgb = 0xc4ba8c;
        } else if (height < 64) {
            rgb = mix(0x5c8046, 0x3f5f36, height / 64.0);
        } else if (height < 128) {
            rgb = mix(0x3f5f36, 0x7a6e5a, (height - 64) / 64.0);
        } else if (height < 192) {
            rgb = mix(0x7a6e5a, 0x9a9a9a, (height - 128) / 64.0);
        } else {
            rgb = 0xeeeef2;
        }
        if (warmth < 0.15f) {
            return mix(rgb, 0xe8ecf0, 0.45);
        }
        return warmth >= 1.5f ? mix(rgb, 0xd9b36a, 0.6) : warmth >= 0.9f ? mix(rgb, 0x9aa83c, 0.4) : rgb;
    }

    private static int mix(int from, int to, double share) {
        double t = Math.max(0, Math.min(1, share));
        int red = (int) Math.round(((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
        int green = (int) Math.round(((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
        int blue = (int) Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return red << 16 | green << 8 | blue;
    }

    private static int shaded(int rgb, double shade) {
        int red = (int) Math.min(255, ((rgb >> 16) & 255) * shade);
        int green = (int) Math.min(255, ((rgb >> 8) & 255) * shade);
        int blue = (int) Math.min(255, (rgb & 255) * shade);
        return red << 16 | green << 8 | blue;
    }
}
