package io.github.roman16.wayfarer;

import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class IslandTests {
    private static final long[] SEEDS = {1, 2, 3, 4};
    private static final int DIRECTIONS = 64;
    private static final int GRID_BLOCKS = 256;
    private static final double SIZE_MARGIN = 0.125;
    private static final int VILLAGE_SPACING = 34;
    private static final int TIMES_AS_FAR = 6;

    private IslandTests() {}

    private static Climate.Sampler sampler(GameTestHelper helper, long seed) {
        NoiseGeneratorSettings settings = helper.getLevel().registryAccess().registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        return RandomState.create(settings, helper.getLevel().registryAccess().lookupOrThrow(Registries.NOISE), seed).sampler();
    }

    private static double continentalness(Climate.Sampler sampler, int x, int z) {
        return Climate.unquantizeCoord(sampler.sample(QuartPos.fromBlock(x), 0, QuartPos.fromBlock(z)).continentalness());
    }

    @GameTest(template = "empty")
    public static void theSeaRunsAllRoundTheIsland(GameTestHelper helper) {
        int edge = Balance.get().world().edgeBlocks();
        for (long seed : SEEDS) {
            Climate.Sampler sampler = sampler(helper, seed);
            for (int direction = 0; direction < DIRECTIONS; direction++) {
                double angle = 2 * Math.PI * direction / DIRECTIONS;
                int x = (int) (Math.cos(angle) * edge);
                int z = (int) (Math.sin(angle) * edge);
                double found = continentalness(sampler, x, z);
                helper.assertTrue(found < IslandShape.LAND, "seed " + seed + " has land at " + x + " " + z + ", continentalness " + found);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everySeedGetsAnIslandOfTheSameSize(GameTestHelper helper) {
        Balance.World world = Balance.get().world();
        double wanted = Math.PI * world.acrossBlocks() * world.acrossBlocks() / 4 / world.dryShare();
        for (long seed : SEEDS) {
            Climate.Sampler sampler = sampler(helper, seed);
            double land = 0;
            for (int x = -world.edgeBlocks(); x < world.edgeBlocks(); x += GRID_BLOCKS) {
                for (int z = -world.edgeBlocks(); z < world.edgeBlocks(); z += GRID_BLOCKS) {
                    if (continentalness(sampler, x, z) > world.landContinentalness()) {
                        land += (double) GRID_BLOCKS * GRID_BLOCKS;
                    }
                }
            }
            helper.assertTrue(Math.abs(land / wanted - 1) < SIZE_MARGIN, "seed " + seed + " has " + Math.round(land / 1e6) + " km² of land, not " + Math.round(wanted / 1e6));
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyWorldBeginsOnLand(GameTestHelper helper) {
        for (long seed : SEEDS) {
            Climate.Sampler sampler = sampler(helper, seed);
            BlockPos spawn = sampler.findSpawnPosition();
            double found = continentalness(sampler, spawn.getX(), spawn.getZ());
            helper.assertTrue(found > IslandShape.LAND, "seed " + seed + " begins in the sea at " + spawn.toShortString() + ", continentalness " + found);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nothingHangsInTheSky(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (String season : List.of("autumn", "spring", "summer", "winter")) {
            ResourceLocation name = ResourceLocation.fromNamespaceAndPath("terralith", "skylands_" + season);
            Holder<Biome> skylands = biomes.getHolderOrThrow(ResourceKey.create(Registries.BIOME, name));
            List<String> islands = skylands.value().getGenerationSettings().features().stream().flatMap(step -> step.stream())
                    .flatMap(feature -> feature.unwrapKey().stream()).map(key -> key.location().getPath()).filter(path -> path.endsWith("floating_islands")).toList();
            helper.assertTrue(islands.isEmpty(), name + " still grows " + islands);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void placesStandFarApart(GameTestHelper helper) {
        var villages = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getOrThrow(BuiltinStructureSets.VILLAGES);
        int spacing = villages.placement() instanceof RandomSpreadStructurePlacement spread ? spread.spacing() : 0;
        helper.assertTrue(spacing == VILLAGE_SPACING * TIMES_AS_FAR, "villages stand " + spacing + " chunks apart, not " + VILLAGE_SPACING * TIMES_AS_FAR);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyWorldHasAllEightRegionsWhereTheyBelong(GameTestHelper helper) {
        NoiseGeneratorSettings settings = helper.getLevel().registryAccess().registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        Balance.Layout balance = Balance.get().layout();
        for (long seed : SEEDS) {
            RandomState state = RandomState.create(settings, helper.getLevel().registryAccess().lookupOrThrow(Registries.NOISE), seed);
            Layout layout = RegionClimate.of(state).orElseThrow();
            Map<Layout.Place, BlockPos> places = layout.places();
            helper.assertTrue(places.keySet().equals(EnumSet.allOf(Layout.Place.class)), "seed " + seed + " has only " + places.keySet());
            places.forEach((place, at) -> places.forEach((other, beside) -> {
                int apart = place == Layout.Place.CASTLE || other == Layout.Place.CASTLE ? balance.castleApartBlocks() : balance.apartBlocks() - 128;
                helper.assertTrue(place == other || Math.hypot(at.getX() - beside.getX(), at.getZ() - beside.getZ()) >= apart, "seed " + seed + " lays " + place + " and " + other + " into each other");
            }));
            helper.assertTrue(places.get(Layout.Place.SNOW).getZ() < 0 && places.get(Layout.Place.DESERT).getZ() > 0 && places.get(Layout.Place.JUNGLE).getZ() > 0, "seed " + seed + " has its snow in the south or its desert in the north");
            BlockPos sands = places.get(Layout.Place.DESERT);
            BlockPos snow = places.get(Layout.Place.SNOW);
            helper.assertTrue(warmth(state, sands) > 0.55 && warmth(state, snow) < -0.45, "seed " + seed + " has a desert of " + warmth(state, sands) + " and snow of " + warmth(state, snow) + " warmth");
        }
        helper.succeed();
    }

    private static double warmth(RandomState state, BlockPos at) {
        return Climate.unquantizeCoord(state.sampler().sample(QuartPos.fromBlock(at.getX()), 16, QuartPos.fromBlock(at.getZ())).temperature());
    }
}
