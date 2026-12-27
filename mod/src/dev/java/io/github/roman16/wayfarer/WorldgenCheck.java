package io.github.roman16.wayfarer;

import com.google.gson.JsonElement;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.slf4j.Logger;

final class WorldgenCheck {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int SHOWN = 8;
    private static final int REACH = 4096;
    private static final int STEP = 256;

    private WorldgenCheck() {}

    static int run(CommandContext<CommandSourceStack> context) {
        RegistryAccess server = context.getSource().getServer().registryAccess();
        RegistryAccess own;
        String serverPrint;
        String ownPrint;
        try {
            own = (RegistryAccess) Class.forName("mobius.seedrenderer.dh.ClientWorldgen").getMethod("get").invoke(null);
            Class<?> sharing = Class.forName("mobius.seedrenderer.net.SeedSharing");
            serverPrint = (String) sharing.getMethod("fingerprintOf", RegistryAccess.class).invoke(null, server);
            ownPrint = (String) sharing.getMethod("fingerprintOf", RegistryAccess.class).invoke(null, own);
        } catch (ReflectiveOperationException missing) {
            LOGGER.error("worldgen check failed", missing);
            throw new IllegalStateException("worldgen check failed: " + missing.getCause(), missing);
        }
        List<String> differ = new ArrayList<>();
        differ.addAll(names(server, own, Registries.BIOME));
        differ.addAll(names(server, own, Registries.PLACED_FEATURE));
        differ.addAll(names(server, own, Registries.NOISE));
        differ.addAll(names(server, own, Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST));
        differ.addAll(values(server, own, Registries.NOISE_SETTINGS, NoiseGeneratorSettings.DIRECT_CODEC));
        differ.addAll(values(server, own, Registries.DENSITY_FUNCTION, DensityFunction.DIRECT_CODEC));
        differ.addAll(land(context.getSource().getServer().overworld()));
        differ.forEach(line -> LOGGER.info("worldgen check: {}", line));
        String said = "server " + serverPrint + ", SeedGen's own " + ownPrint + ", " + differ.size() + " entries differ"
                + (differ.isEmpty() ? "" : ": " + String.join("; ", differ.subList(0, Math.min(SHOWN, differ.size()))));
        context.getSource().sendSuccess(() -> Component.literal(said), false);
        return differ.isEmpty() ? 1 : 0;
    }

    private static List<String> land(ServerLevel level) {
        Object basis;
        try {
            basis = Class.forName("mobius.seedrenderer.dh.WorldBasis").getMethod("fromSeed", ResourceKey.class, long.class, ResourceLocation.class)
                    .invoke(null, Level.OVERWORLD, level.getSeed(), ResourceLocation.withDefaultNamespace("overworld"));
            NoiseBasedChunkGenerator ownGenerator = (NoiseBasedChunkGenerator) basis.getClass().getMethod("generator").invoke(basis);
            RandomState ownState = (RandomState) basis.getClass().getMethod("randomState").invoke(basis);
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            RandomState state = level.getChunkSource().randomState();
            List<String> differ = new ArrayList<>();
            for (int x = -REACH; x <= REACH; x += STEP) {
                for (int z = -REACH; z <= REACH; z += STEP) {
                    int height = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state);
                    int ownHeight = ownGenerator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, ownState);
                    String biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(height), QuartPos.fromBlock(z), state.sampler())
                            .unwrapKey().map(key -> key.location().toString()).orElse("?");
                    String ownBiome = ownGenerator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(height), QuartPos.fromBlock(z), ownState.sampler())
                            .unwrapKey().map(key -> key.location().toString()).orElse("?");
                    if (height != ownHeight || !biome.equals(ownBiome)) {
                        differ.add("at " + x + " " + z + " the server has " + biome + " at " + height + ", SeedGen " + ownBiome + " at " + ownHeight);
                    }
                }
            }
            return differ;
        } catch (ReflectiveOperationException missing) {
            LOGGER.error("worldgen check failed", missing);
            throw new IllegalStateException("worldgen check failed: " + missing.getCause(), missing);
        }
    }

    private static <T> List<String> names(RegistryAccess server, RegistryAccess own, ResourceKey<? extends Registry<T>> which) {
        List<String> differ = new ArrayList<>();
        var there = own.registryOrThrow(which).registryKeySet();
        var here = server.registryOrThrow(which).registryKeySet();
        here.stream().filter(key -> !there.contains(key)).forEach(key -> differ.add("only the server has " + key.location()));
        there.stream().filter(key -> !here.contains(key)).forEach(key -> differ.add("only SeedGen has " + key.location()));
        return differ;
    }

    private static <T> List<String> values(RegistryAccess server, RegistryAccess own, ResourceKey<? extends Registry<T>> which, Codec<T> codec) {
        Map<String, String> here = encoded(server, which, codec);
        Map<String, String> there = encoded(own, which, codec);
        List<String> differ = new ArrayList<>();
        here.forEach((name, json) -> {
            String other = there.get(name);
            if (other == null) {
                differ.add("only the server has " + name);
            } else if (!other.equals(json)) {
                differ.add(name + " differs");
                LOGGER.info("worldgen check: {} on the server: {}", name, json);
                LOGGER.info("worldgen check: {} in SeedGen's copy: {}", name, other);
            }
        });
        there.keySet().stream().filter(name -> !here.containsKey(name)).forEach(name -> differ.add("only SeedGen has " + name));
        return differ;
    }

    private static <T> Map<String, String> encoded(RegistryAccess access, ResourceKey<? extends Registry<T>> which, Codec<T> codec) {
        DynamicOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, access);
        Map<String, String> encoded = new TreeMap<>();
        Registry<T> registry = access.registryOrThrow(which);
        registry.entrySet().forEach(entry -> encoded.put(entry.getKey().location().toString(),
                codec.encodeStart(ops, entry.getValue()).result().map(JsonElement::toString).orElse("unencodable")));
        return encoded;
    }
}
