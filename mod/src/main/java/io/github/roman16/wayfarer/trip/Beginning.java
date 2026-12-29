package io.github.roman16.wayfarer.trip;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talks;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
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
    private static final int CHUNK = 16;
    private static final int CLEARED = 4;
    private static final int CLEAR_TICKS = 48000;
    private static final int FRESH_TICKS = 20;
    private static final int GENTLE = 6;
    private static final Duration LOOKING = Duration.ofSeconds(10);
    private static final List<TagKey<Biome>> OPEN = List.of(Tags.Biomes.IS_BADLANDS, Tags.Biomes.IS_PLAINS, Tags.Biomes.IS_SAVANNA, Tags.Biomes.IS_SPARSE_VEGETATION);
    private static final List<TagKey<Biome>> WOODED = List.of(BiomeTags.IS_FOREST, BiomeTags.IS_JUNGLE, BiomeTags.IS_TAIGA, Tags.Biomes.IS_DENSE_VEGETATION, Tags.Biomes.IS_SWAMP);
    private static final int HILL_BLOCKS = 512;
    private static final int HILL_HIGH = 128;
    private static final int HILL_STEP = 64;
    private static final int HINT_TICKS = 140;
    private static final int RINGS = 4;
    private static final int RING_STEP = 128;
    private static final int SIDES = 32;
    private static final int SEA_STEP = 128;
    private static final int SEAT_BLOCKS = 4;
    private static final int SEAT_DEGREES = 130;
    private static final int TOO_HIGH_COUNTS = 8;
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
        BlockPos mine = wood(land, level.getSharedSpawnPos());
        long wooded = System.nanoTime();
        BlockPos start = hill(level, land, level.getSharedSpawnPos(), mine);
        long climbed = System.nanoTime();
        BlockPos fire = campfire(level, start);
        BlockPos stranger = campfire(level, strangerSpot(land, start, mine));
        Trip trip = Trip.of(level.getServer());
        trip.begin(fire, mine, stranger);
        level.setDefaultSpawnPos(fire.above(), 0);
        evening(level);
        Campfires.beside(level, stranger).ifPresent(at -> Works.spawn(level, Things.PERSON.get(), at, Compasses.yaw(at, Vec3.atCenterOf(stranger)), person -> {
            person.who(Person.Who.STRANGER);
            person.low(true);
        }));
        LOGGER.info("the trip begins at {}, the forest's shard lies near {}, {} blocks away, found in {} ms, {} for the hill and {} for the forest", fire.toShortString(), mine.toShortString(),
                Math.round(Math.sqrt(fire.distSqr(mine.atY(fire.getY())))), (System.nanoTime() - started) / 1_000_000, (climbed - wooded) / 1_000_000, (wooded - started) / 1_000_000);
    }

    private static void evening(ServerLevel level) {
        level.setDayTime(Balance.get().trip().beginTick());
        level.setWeatherParameters(CLEAR_TICKS, 0, false, false);
    }

    private static BlockPos campfire(ServerLevel level, BlockPos near) {
        level.getChunk(near);
        BlockPos at = Land.ground(level, near.getX(), near.getZ()).above();
        Works.clear(level, at, CLEARED, 16);
        level.setBlockAndUpdate(at, Blocks.CAMPFIRE.defaultBlockState());
        return at;
    }

    private record Hill(BlockPos at, double view) {}

    private static BlockPos hill(ServerLevel level, Land land, BlockPos spawn, BlockPos mine) {
        List<BlockPos> spots = new ArrayList<>();
        for (int dx = -HILL_BLOCKS; dx <= HILL_BLOCKS; dx += HILL_STEP) {
            for (int dz = -HILL_BLOCKS; dz <= HILL_BLOCKS; dz += HILL_STEP) {
                spots.add(spawn.offset(dx, 0, dz));
            }
        }
        record Spot(BlockPos at, double worth) {}
        int least = Balance.get().trip().beamFromBlocks();
        List<BlockPos> hills = spots.parallelStream().filter(spot -> Math.hypot(spot.getX() - mine.getX(), spot.getZ() - mine.getZ()) >= least).map(spot -> spot.atY(land.surface(spot.getX(), spot.getZ()))).map(spot -> new Spot(spot, openness(land, spot, mine)))
                .sorted(Comparator.comparingDouble(Spot::worth).reversed()).map(Spot::at).toList();
        int looked = 0;
        long until = System.nanoTime() + LOOKING.toNanos();
        Hill best = new Hill(spawn, 0);
        for (BlockPos hill : hills) {
            if (land.spread(hill.getX(), hill.getZ(), 8) > GENTLE || !land.dry(hill.getX(), hill.getZ(), 8)) {
                continue;
            }
            looked++;
            Hill found = new Hill(hill, view(level, hill, mine));
            best = found.view() > best.view() ? found : best;
            if (best.view() >= CLEAR_VIEW || System.nanoTime() > until) {
                break;
            }
        }
        LOGGER.info("{} of the sky towards the beam is open from {} in {}, the best of {} hills", Math.round(best.view() * 100) + "%", best.at().toShortString(), land.biome(best.at().getX(), best.at().getZ()).getRegisteredName(), looked);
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

    private static BlockPos strangerSpot(Land land, BlockPos start, BlockPos mine) {
        Vec3 way = Vec3.atCenterOf(mine).subtract(Vec3.atCenterOf(start)).multiply(1, 0, 1).normalize();
        int blocks = Balance.get().trip().strangerBlocks();
        for (int degrees : new int[] {20, -20, 35, -35, 0, 60, -60, 90, -90, 180}) {
            Vec3 at = Vec3.atCenterOf(start).add(way.yRot((float) Math.toRadians(degrees)).scale(blocks));
            if (land.spread((int) at.x, (int) at.z, 8) <= GENTLE && land.dry((int) at.x, (int) at.z, 8)) {
                return BlockPos.containing(at);
            }
        }
        return BlockPos.containing(Vec3.atCenterOf(start).add(way.scale(blocks)));
    }

    private record Spot(int x, int z, double woods) {}

    static BlockPos wood(Land land, BlockPos start) {
        Balance.Trip balance = Balance.get().trip();
        int wide = balance.beamToBlocks() - balance.beamFromBlocks();
        for (int ring = 0; ring < RINGS; ring++) {
            Optional<Spot> found = spots(land, start, balance.beamFromBlocks() + ring * wide, balance.beamToBlocks() + ring * wide).stream().max(Comparator.comparingDouble(Spot::woods));
            if (found.isPresent()) {
                return new BlockPos(found.get().x(), land.seaLevel(), found.get().z());
            }
        }
        LOGGER.warn("no land for the forest's shard around {}: it lies at the start", start.toShortString());
        return start;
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
        Vec3 seat = seat(fire, Vec3.atCenterOf(trip.mine()).subtract(fire));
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
        player.teleportTo(level, at.x, at.y, at.z, Compasses.yaw(at, Vec3.atCenterOf(trip.mine())), 0);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (!trip.begun() || trip.shardTaken() || trip.beamTold() || server.getPlayerCount() == 0) {
            return;
        }
        long time = Math.floorMod(server.overworld().getDayTime(), (long) Level.TICKS_PER_DAY);
        int rises = Balance.get().beam().duskTicks() + Balance.get().beam().fadeTicks() / 2;
        if (time == rises) {
            Talks.narrate(server, "trip.wayfarer.rises");
        } else if (time == rises + HINT_TICKS) {
            Talks.narrate(server, "trip.wayfarer.compass");
            trip.tellBeam();
        }
    }
}
