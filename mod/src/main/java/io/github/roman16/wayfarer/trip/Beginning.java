package io.github.roman16.wayfarer.trip;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.DesertClimate;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Town;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Beginning {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double CLEAR_VIEW = 0.8;
    private static final double EYE = 1.6;
    private static final double GENTLE_RISE = 0.05;
    private static final double RISE_COUNTS = 8;
    private static final int[] AHEAD = {16, 32, 64, 128};
    private static final int AROUND_ENTRANCE = 80;
    private static final int[] DEPTHS = {0, 32};
    private static final int ALONE_CHUNKS = 5;
    private static final int CHUNK = 16;
    private static final int CLEARED = 7;
    private static final int CLEAR_TICKS = 48000;
    private static final List<BlockPos> CORNERS = List.of(BlockPos.ZERO, new BlockPos(32, 0, 32), new BlockPos(-32, 0, 32), new BlockPos(32, 0, -32), new BlockPos(-32, 0, -32));
    private static final int FRESH_TICKS = 20;
    private static final int GENTLE = 6;
    private static final Duration LOOKING = Duration.ofSeconds(10);
    private static final List<TagKey<Biome>> OPEN = List.of(Tags.Biomes.IS_BADLANDS, Tags.Biomes.IS_PLAINS, Tags.Biomes.IS_SAVANNA, Tags.Biomes.IS_SPARSE_VEGETATION);
    private static final TagKey<Biome> OVERGROWN = TagKey.create(Registries.BIOME, Wayfarer.id("overgrown_below"));
    private static final List<TagKey<Biome>> WOODED = List.of(BiomeTags.IS_FOREST, BiomeTags.IS_JUNGLE, BiomeTags.IS_TAIGA, Tags.Biomes.IS_DENSE_VEGETATION, Tags.Biomes.IS_SWAMP);
    private static final int HILL_BLOCKS = 512;
    private static final int HILL_HIGH = 128;
    private static final int HILL_STEP = 64;
    private static final int HINT_TICKS = 380;
    private static final int NINTH_BLOCKS = 3;
    private static final int RINGS = 4;
    private static final int RING_STEP = 128;
    private static final int SIDES = 32;
    private static final int SEA_STEP = 128;
    private static final int SEAT_BLOCKS = 4;
    private static final int SEAT_DEGREES = 160;
    private static final int TOO_HIGH_COUNTS = 8;
    private static final int TRAMPLED = 7;
    private static final int WOOD_BLOCKS = 96;

    private Beginning() {}

    @SubscribeEvent
    static void started(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        if (!Trip.of(server).begun() && level.getGameTime() < FRESH_TICKS && level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator) {
            begin(level);
        }
    }

    static void begin(ServerLevel level) {
        long started = System.nanoTime();
        Land land = new Land(level);
        BlockPos sands = DesertClimate.place(level.getChunkSource().randomState()).orElseThrow(() -> new IllegalStateException("no desert is laid in this world"));
        Town.Site site = wood(level, land, level.getSharedSpawnPos(), sands);
        long wooded = System.nanoTime();
        BlockPos start = hill(level, land, level.getSharedSpawnPos(), site.middle(), sands);
        long climbed = System.nanoTime();
        BlockPos fire = campfire(level, start);
        Vec3 way = Vec3.atCenterOf(site.middle()).subtract(Vec3.atCenterOf(fire)).multiply(1, 0, 1).normalize();
        stones(level, fire, way);
        Trip.of(level.getServer()).begin(fire);
        Desert.of(level.getServer()).settle(sands);
        Forest.of(level.getServer()).settle(site);
        level.setDefaultSpawnPos(fire.above(), 0);
        evening(level);
        BlockPos seat = Evenings.seatOfTheMan(fire, way);
        Vec3 at = Vec3.atBottomCenterOf(Land.ground(level, seat.getX(), seat.getZ()).above());
        Works.spawn(level, Things.PERSON.get(), at, Compasses.yaw(at, Vec3.atCenterOf(fire)), person -> {
            person.who(Person.Who.WAYFARER);
            person.posture(Person.Posture.DYING);
        });
        LOGGER.info("the trip begins at {}, the forest's shard lies near {}, {} blocks away, the desert around {}, {} blocks away, found in {} ms, {} for the hill and {} for the forest", fire.toShortString(),
                site.middle().toShortString(), Math.round(Math.sqrt(fire.distSqr(site.middle().atY(fire.getY())))), sands.toShortString(), Math.round(Math.sqrt(fire.distSqr(sands.atY(fire.getY())))), (System.nanoTime() - started) / 1_000_000, (climbed - wooded) / 1_000_000, (wooded - started) / 1_000_000);
    }

    private static void evening(ServerLevel level) {
        level.setDayTime(Balance.get().trip().beginTick());
        level.setWeatherParameters(CLEAR_TICKS, 0, false, false);
    }

    private static BlockPos campfire(ServerLevel level, BlockPos near) {
        level.getChunk(near);
        BlockPos at = Land.ground(level, near.getX(), near.getZ()).above();
        Works.clear(level, at, CLEARED, 16);
        Works.trample(level, at, TRAMPLED);
        level.setBlockAndUpdate(at, Blocks.CAMPFIRE.defaultBlockState());
        return at;
    }

    private static void stones(ServerLevel level, BlockPos fire, Vec3 way) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) {
                    stone(level, fire.offset(dx, 0, dz));
                }
            }
        }
        stone(level, BlockPos.containing(Vec3.atCenterOf(fire).add(way.scale(NINTH_BLOCKS))));
    }

    private static void stone(ServerLevel level, BlockPos near) {
        BlockPos at = Land.ground(level, near.getX(), near.getZ()).above();
        level.setBlockAndUpdate(at, Things.SMALL_STONE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(Works.mix(at, 4))));
    }

    private record Hill(BlockPos at, double view) {}

    private static BlockPos hill(ServerLevel level, Land land, BlockPos spawn, BlockPos mine, BlockPos sands) {
        List<BlockPos> spots = new ArrayList<>();
        for (int dx = -HILL_BLOCKS; dx <= HILL_BLOCKS; dx += HILL_STEP) {
            for (int dz = -HILL_BLOCKS; dz <= HILL_BLOCKS; dz += HILL_STEP) {
                spots.add(spawn.offset(dx, 0, dz));
            }
        }
        record Spot(BlockPos at, double worth) {}
        int least = Balance.get().trip().beamFromBlocks();
        List<BlockPos> hills = spots.parallelStream().filter(spot -> Math.hypot(spot.getX() - mine.getX(), spot.getZ() - mine.getZ()) >= least).map(spot -> spot.atY(land.surface(spot.getX(), spot.getZ()))).map(spot -> new Spot(spot, (openness(land, spot, mine) + openness(land, spot, sands)) / 2))
                .sorted(Comparator.comparingDouble(Spot::worth).reversed()).map(Spot::at).toList();
        int looked = 0;
        long until = System.nanoTime() + LOOKING.toNanos();
        Hill best = new Hill(spawn, 0);
        for (BlockPos hill : hills) {
            if (land.spread(hill.getX(), hill.getZ(), 8) > GENTLE || !land.dry(hill.getX(), hill.getZ(), 8)) {
                continue;
            }
            looked++;
            Hill found = new Hill(hill, Math.min(view(level, hill, mine), view(level, hill, sands)));
            best = found.view() > best.view() ? found : best;
            if (best.view() >= CLEAR_VIEW || System.nanoTime() > until) {
                break;
            }
        }
        LOGGER.info("{} of the sky towards the beams is open from {} in {}, the best of {} hills", Math.round(best.view() * 100) + "%", best.at().toShortString(), land.biome(best.at().getX(), best.at().getZ()).getRegisteredName(), looked);
        return best.at();
    }

    private static double view(ServerLevel level, BlockPos hill, BlockPos mine) {
        Vec3 way = Vec3.atCenterOf(mine).subtract(Vec3.atCenterOf(hill)).multiply(1, 0, 1).normalize();
        for (int along = -CHUNK / 2; along <= Compasses.GLANCE_BLOCKS; along += CHUNK / 2) {
            level.getChunk(BlockPos.containing(Vec3.atCenterOf(hill).add(way.scale(along))));
        }
        Vec3 seat = seat(Vec3.atBottomCenterOf(hill), way);
        level.getChunk(BlockPos.containing(seat));
        BlockPos feet = Land.ground(level, (int) Math.floor(seat.x), (int) Math.floor(seat.z)).above();
        return Compasses.open(level, Vec3.atBottomCenterOf(feet).add(0, EYE, 0), Compasses.yaw(Vec3.ZERO, way));
    }

    private static Vec3 seat(Vec3 fire, Vec3 way) {
        return fire.add(Vec3.directionFromRotation(0, Compasses.yaw(Vec3.ZERO, way) + SEAT_DEGREES).scale(SEAT_BLOCKS));
    }

    private static double openness(Land land, BlockPos spot, BlockPos mine) {
        Holder<Biome> biome = land.biome(spot.getX(), spot.getZ());
        Vec3 from = Vec3.atCenterOf(spot);
        Vec3 way = Vec3.atCenterOf(mine).subtract(from).multiply(1, 0, 1).normalize();
        double rise = IntStream.of(AHEAD).mapToDouble(blocks -> (land.surface(from.add(way.scale(blocks))) - spot.getY() - EYE) / blocks).max().orElse(0);
        int woods = WOODED.stream().anyMatch(biome::is) ? 2 : OPEN.stream().anyMatch(biome::is) ? 0 : 1;
        double height = (Math.min(spot.getY(), HILL_HIGH) - TOO_HIGH_COUNTS * Math.max(0, spot.getY() - HILL_HIGH)) / (double) HILL_BLOCKS;
        return height - woods - (rise > GENTLE_RISE ? rise * RISE_COUNTS : 0);
    }

    private record Spot(int x, int z, double woods) {}

    static Town.Site wood(ServerLevel level, Land land, BlockPos start, BlockPos sands) {
        Balance.Trip balance = Balance.get().trip();
        int wide = balance.beamToBlocks() - balance.beamFromBlocks();
        for (int ring = 0; ring < RINGS; ring++) {
            List<Spot> found = spots(land, start, balance.beamFromBlocks() + ring * wide, balance.beamToBlocks() + ring * wide).stream().filter(spot -> Math.hypot(spot.x() - sands.getX(), spot.z() - sands.getZ()) >= balance.beamFromBlocks()).sorted(Comparator.comparingDouble(Spot::woods).reversed()).toList();
            Optional<Town.Site> alone = found.stream().filter(spot -> alone(level, land, spot)).map(spot -> site(level, land, spot)).findFirst();
            if (alone.isPresent() || !found.isEmpty()) {
                return alone.orElseGet(() -> site(level, land, found.getFirst()));
            }
        }
        LOGGER.warn("no land for the forest's shard around {}: it lies at the start", start.toShortString());
        return site(level, land, new Spot(start.getX(), start.getZ(), 0));
    }

    private static boolean alone(ServerLevel level, Land land, Spot spot) {
        ChunkPos chunk = new ChunkPos(new BlockPos(spot.x(), 0, spot.z()));
        ChunkGeneratorStructureState places = level.getChunkSource().getGeneratorState();
        return land.dry(spot.x(), spot.z(), Town.HALF / 2) && IntStream.of(DEPTHS).allMatch(y -> CORNERS.stream().noneMatch(corner -> land.below(spot.x() + corner.getX(), y, spot.z() + corner.getZ()).is(OVERGROWN)))
                && places.possibleStructureSets().stream().filter(set -> !set.is(Wayfarer.id("town"))).noneMatch(set -> places.hasStructureChunkInRange(set, chunk.x, chunk.z, ALONE_CHUNKS));
    }

    private static Town.Site site(ServerLevel level, Land land, Spot spot) {
        ChunkPos chunk = new ChunkPos(new BlockPos(spot.x(), 0, spot.z()));
        return gate(level, land, chunk, Town.HALF).or(() -> gate(level, land, chunk, AROUND_ENTRANCE)).orElseGet(() -> Town.Site.at(chunk, rim(level, land, chunk, AROUND_ENTRANCE), Direction.NORTH));
    }

    private static int rim(ServerLevel level, Land land, ChunkPos chunk, int around) {
        return Math.max(land.lowest(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), around) - Town.COVER, level.getMinBuildHeight() + Town.DEPTH);
    }

    private static Optional<Town.Site> gate(ServerLevel level, Land land, ChunkPos chunk, int around) {
        int rim = rim(level, land, chunk, around);
        record Gate(Town.Site site, int spread) {}
        return Direction.Plane.HORIZONTAL.stream().map(way -> Town.Site.at(chunk, rim, way)).flatMap(site -> Mine.spots(land, site).stream().findFirst().map(best -> new Gate(site, best.spread())).stream())
                .min(Comparator.comparingInt(Gate::spread)).map(Gate::site);
    }

    private static List<Spot> spots(Land land, BlockPos start, int from, int to) {
        List<BlockPos> ring = new ArrayList<>();
        for (int out = from; out <= to; out += RING_STEP) {
            for (int side = 0; side < SIDES; side++) {
                double angle = Math.PI * 2 * side / SIDES;
                ring.add(start.offset((int) (Math.cos(angle) * out), 0, (int) (Math.sin(angle) * out)));
            }
        }
        return ring.parallelStream().filter(at -> !land.sea(at.getX(), at.getZ()) && !overSea(land, start, at.getX(), at.getZ()))
                .map(at -> new Spot(at.getX(), at.getZ(), woods(land, at.getX(), at.getZ()))).toList();
    }

    private static double woods(Land land, int x, int z) {
        int wooded = 0;
        for (int dx = -WOOD_BLOCKS; dx <= WOOD_BLOCKS; dx += WOOD_BLOCKS / 2) {
            for (int dz = -WOOD_BLOCKS; dz <= WOOD_BLOCKS; dz += WOOD_BLOCKS / 2) {
                wooded += land.biome(x + dx, z + dz).is(BiomeTags.IS_FOREST) ? 1 : 0;
            }
        }
        return wooded;
    }

    private static boolean overSea(Land land, BlockPos start, int x, int z) {
        double length = Math.hypot(x - start.getX(), z - start.getZ());
        for (int along = SEA_STEP; along < length; along += SEA_STEP) {
            if (land.sea((int) (start.getX() + (x - start.getX()) * along / length), (int) (start.getZ() + (z - start.getZ()) * along / length))) {
                return true;
            }
        }
        return false;
    }

    private static void kit(ServerPlayer player) {
        for (String entry : Balance.get().trip().kit()) {
            String[] words = entry.split(" ");
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(words[0]))
                    .ifPresentOrElse(item -> player.getInventory().add(new ItemStack(item, Integer.parseInt(words[1]))), () -> LOGGER.warn("{} is in no mod, so nobody gets it", words[0]));
        }
    }

    private static Vec3 byTheFire(ServerLevel level, Trip trip) {
        Vec3 fire = Vec3.atBottomCenterOf(trip.begin());
        Vec3 seat = seat(fire, Vec3.atCenterOf(Beams.first(level.getServer())).subtract(fire));
        return Campfires.beside(level, BlockPos.containing(seat)).or(() -> Campfires.beside(level, trip.begin())).orElse(fire.add(0, 1, 0));
    }

    private static Vec3 beside(ServerLevel level, ServerPlayer friend) {
        BlockPos ground = Land.ground(level, friend.getBlockX(), friend.getBlockZ()).above();
        return Campfires.beside(level, friend.onGround() ? friend.blockPosition() : ground).or(() -> Campfires.beside(level, ground)).orElse(friend.position());
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Trip trip = Trip.of(player.server);
        ServerLevel level = player.server.overworld();
        if (trip.begun() && trip.nobodyYet()) {
            evening(level);
        }
        if (!trip.begun() || !trip.meet(player.getUUID())) {
            return;
        }
        kit(player);
        List<ServerPlayer> others = level.getPlayers(other -> other != player && other.isAlive() && !other.isSpectator());
        Vec3 at = others.isEmpty() ? byTheFire(level, trip) : beside(level, others.getFirst());
        trip.fire(player.getUUID(), trip.begin());
        player.teleportTo(level, at.x, at.y, at.z, Compasses.yaw(at, Vec3.atCenterOf(Beams.first(level.getServer()))), 0);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (!trip.begun() || Regions.done(server) > 0 || trip.beamTold() || server.getPlayerCount() == 0) {
            return;
        }
        long time = Math.floorMod(server.overworld().getDayTime(), (long) Level.TICKS_PER_DAY);
        int rises = Evenings.rises();
        if (time == rises) {
            Talks.narrate(server, "trip.wayfarer.rises");
        } else if (time == rises + HINT_TICKS) {
            Talks.narrate(server, "trip.wayfarer.compass");
            trip.tellBeam();
        }
    }
}
