package io.github.roman16.wayfarer.trip;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Way {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_trip", Comparator.comparingLong(ChunkPos::toLong), 200);
    private static final double TOWARDS_BEAM = 0.5;
    private static final int AGAIN_BLOCKS = 64;
    private static final int BANKS = 3;
    private static final int CANDIDATES = 8;
    private static final int CARRIED_BLOCKS = 256;
    private static final int CHUNK = 16;
    private static final int CREEK_HALF = 16;
    private static final int EVERY_TICKS = 20;
    private static final int GENTLE = 3;
    private static final int LATEST = 4;
    private static final int LOADED_BLOCKS = 64;
    private static final int MINE_BLOCKS = 24;
    private static final int MINE_EARLY = 256;
    private static final int MINE_STEEP = 12;
    private static final int MOVED_BLOCKS = 24;
    private static final int NEAR_MINE = 512;
    private static final int REMEMBER_TICKS = 200;
    private static final int SIDES = 8;
    private static final int SPAN = 256;
    private static final int STEP = 8;
    private static final int WIDEST = 3;
    private static final Map<UUID, Vec3> before = new HashMap<>();
    private static final Map<UUID, Vec3> heading = new HashMap<>();
    private static final Map<UUID, Vec3> searched = new HashMap<>();
    private static final Deque<Trip.Station> others = new ArrayDeque<>();
    private static final List<BlockPos> spoiled = new ArrayList<>();
    private static Land land;
    private static int late;
    private static Search search;

    private Way() {}

    private record Search(Trip.Kind kind, String player, CompletableFuture<List<Trip.Station>> found) {}

    private static Land land(ServerLevel level) {
        if (land == null) {
            land = new Land(level);
        }
        return land;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (!trip.begun() || server.getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        ServerLevel level = server.overworld();
        List<ServerPlayer> players = level.getPlayers(player -> !player.isSpectator());
        if (server.getTickCount() % REMEMBER_TICKS == 0) {
            players.forEach(Way::remember);
        }
        raise(level, trip, players);
        if (!players.isEmpty()) {
            dig(level, trip, players);
        }
        if (search == null) {
            players.forEach(player -> next(level, trip, player));
        } else if (search.found().isDone()) {
            choose(level, trip, search, players);
            search = null;
        }
    }

    private static void remember(ServerPlayer player) {
        Vec3 last = before.put(player.getUUID(), player.position());
        double moved = last == null ? 0 : last.distanceTo(player.position());
        if (moved > CARRIED_BLOCKS) {
            heading.remove(player.getUUID());
        } else if (moved >= MOVED_BLOCKS) {
            heading.put(player.getUUID(), flat(player.position().subtract(last)));
        }
    }

    private static Vec3 flat(Vec3 way) {
        return way.multiply(1, 0, 1).normalize();
    }

    private static int seen(ServerLevel level) {
        return level.getServer().getPlayerList().getViewDistance() * CHUNK;
    }

    private static int ahead(ServerLevel level) {
        return seen(level) + Balance.get().trip().outOfSightBlocks();
    }

    private static double apart(BlockPos one, BlockPos other) {
        return Math.hypot(one.getX() - other.getX(), one.getZ() - other.getZ());
    }

    private static void raise(ServerLevel level, Trip trip, List<ServerPlayer> players) {
        for (Trip.Kind kind : Trip.Kind.values()) {
            Optional<Trip.Station> waiting = trip.station(kind).filter(found -> !found.raised());
            if (waiting.isEmpty() || !ready(level, waiting.get().at())) {
                continue;
            }
            Trip.Station station = waiting.get();
            boolean seen = inSight(level, players, station.at());
            Optional<String> refused = seen ? Optional.of("a player would see it appear") : Site.refused(level, kind, station);
            if (refused.isPresent()) {
                trip.drop(kind);
                late = seen ? Math.min(late + 1, LATEST) : late;
                LOGGER.info("the {} looks for another place than {}: {}", kind, station.at().toShortString(), refused.get());
                take(level, trip, kind, players);
                continue;
            }
            build(level, trip, kind, station);
        }
    }

    static void build(ServerLevel level, Trip trip, Trip.Kind kind, Trip.Station station) {
        switch (kind) {
            case TOWER -> Tower.raise(level, station);
            case BRIDGE -> Bridge.raise(level, station);
            case GRAVE -> Grave.raise(level, station);
        }
        trip.station(kind, new Trip.Station(station.at(), station.facing(), true));
        late = 0;
        others.clear();
        LOGGER.info("the {} stands at {}", kind, station.at().toShortString());
    }

    private static boolean inSight(ServerLevel level, List<ServerPlayer> players, BlockPos at) {
        return players.stream().anyMatch(player -> apart(player.blockPosition(), at) < seen(level));
    }

    private static void dig(ServerLevel level, Trip trip, List<ServerPlayer> players) {
        BlockPos at = trip.mine();
        ServerPlayer first = players.stream().min(Comparator.comparingDouble(player -> apart(player.blockPosition(), at))).orElseThrow();
        if (trip.mineRaised() || search != null || apart(first.blockPosition(), at) > ahead(level) + MINE_EARLY || !ready(level, at)) {
            return;
        }
        Optional<String> refused = Site.refused(level, at, MINE_BLOCKS, MINE_STEEP);
        Optional<BlockPos> other = refused.isEmpty() ? Optional.empty() : beside(land(level), at);
        if (other.isPresent()) {
            trip.moveMine(other.get());
            LOGGER.info("the mine moves from {} to {}: {}", at.toShortString(), other.get().toShortString(), refused.get());
        } else {
            Vec3 way = Vec3.atCenterOf(at).subtract(first.position());
            BlockPos shard = Mine.raise(level, at, Direction.getNearest(way.x, 0, way.z));
            trip.raiseMine(shard);
            LOGGER.info("the mine is dug, its shard at {}", shard.toShortString());
        }
        Beams.show(level.getServer());
    }

    private static Optional<BlockPos> beside(Land land, BlockPos mine) {
        spoiled.add(mine);
        for (int out = MINE_BLOCKS * 2; out <= MINE_BLOCKS * 8; out += MINE_BLOCKS * 2) {
            for (int side = 0; side < SIDES; side++) {
                Vec3 at = Vec3.atCenterOf(spoiled.getFirst()).add(new Vec3(out, 0, 0).yRot((float) (Math.PI * 2 * side / SIDES)));
                BlockPos spot = BlockPos.containing(at.x, land.surface(at), at.z);
                if (!spoiled.contains(spot) && land.spread(spot.getX(), spot.getZ(), CREEK_HALF) <= MINE_STEEP && land.dry(spot.getX(), spot.getZ(), CREEK_HALF)) {
                    return Optional.of(spot);
                }
            }
        }
        return Optional.empty();
    }

    private static boolean ready(ServerLevel level, BlockPos at) {
        ChunkPos chunk = new ChunkPos(at);
        level.getChunkSource().addRegionTicket(TICKET, chunk, LOADED_BLOCKS / CHUNK + 1, chunk);
        return Land.loaded(level, at, LOADED_BLOCKS);
    }

    private static double gap(Trip trip) {
        return (apart(trip.begin(), trip.mine()) - Balance.get().trip().firstBlocks()) / Trip.Kind.values().length - SPAN / 2.0;
    }

    private static void next(ServerLevel level, Trip trip, ServerPlayer player) {
        Balance.Trip balance = Balance.get().trip();
        Optional<Trip.Kind> kind = Arrays.stream(Trip.Kind.values()).filter(each -> trip.station(each).isEmpty()).findFirst();
        boolean waiting = Arrays.stream(Trip.Kind.values()).anyMatch(each -> trip.station(each).filter(station -> !station.raised()).isPresent());
        BlockPos at = player.blockPosition();
        int ahead = ahead(level);
        if (search != null || kind.isEmpty() || waiting || trip.shardTaken() || apart(at, trip.mine()) < NEAR_MINE + ahead
                || Optional.ofNullable(searched.get(player.getUUID())).filter(last -> last.closerThan(player.position(), AGAIN_BLOCKS)).isPresent()) {
            return;
        }
        boolean far = apart(at, trip.begin()) >= balance.firstBlocks() - ahead
                && Arrays.stream(Trip.Kind.values()).flatMap(each -> trip.station(each).stream()).allMatch(station -> apart(at, station.at()) >= gap(trip) - ahead);
        Vec3 beam = flat(Vec3.atCenterOf(trip.mine()).subtract(player.position()));
        Vec3 way = heading.getOrDefault(player.getUUID(), Vec3.ZERO);
        if (!far || way.dot(beam) < TOWARDS_BEAM) {
            return;
        }
        searched.put(player.getUUID(), player.position());
        Land land = land(level);
        Vec3 from = player.position();
        search = new Search(kind.get(), player.getScoreboardName(), CompletableFuture.supplyAsync(() -> find(land, kind.get(), from, way, ahead + late * AGAIN_BLOCKS), Util.backgroundExecutor()));
    }

    private static void choose(ServerLevel level, Trip trip, Search search, List<ServerPlayer> players) {
        Balance.Trip balance = Balance.get().trip();
        others.clear();
        try {
            List<BlockPos> built = Stream.concat(Stream.of(trip.begin(), trip.stranger()), Arrays.stream(Trip.Kind.values()).flatMap(each -> trip.station(each).stream()).map(Trip.Station::at)).toList();
            search.found().join().stream().filter(station -> apart(station.at(), trip.mine()) >= NEAR_MINE)
                    .filter(station -> built.stream().allMatch(other -> apart(station.at(), other) >= balance.firstBlocks() / 2.0)).forEach(others::add);
        } catch (CompletionException exception) {
            LOGGER.error("the search for the {}'s place failed: {}", search.kind(), exception.getCause().toString());
        }
        take(level, trip, search.kind(), players);
    }

    private static void take(ServerLevel level, Trip trip, Trip.Kind kind, List<ServerPlayer> players) {
        while (!others.isEmpty()) {
            Trip.Station station = others.poll();
            if (!inSight(level, players, station.at())) {
                trip.station(kind, station);
                LOGGER.info("the {} goes up at {}", kind, station.at().toShortString());
                return;
            }
        }
    }

    static List<Trip.Station> find(Land land, Trip.Kind kind, Vec3 from, Vec3 way, int ahead) {
        return switch (kind) {
            case TOWER -> flat(land, from, way, ahead, STEP);
            case BRIDGE -> Stream.concat(crossings(land, from, way, ahead).stream(), flat(land, from, way, ahead, CREEK_HALF).stream()).toList();
            case GRAVE -> hills(land, from, way, ahead);
        };
    }

    private static Vec3 spot(Vec3 from, Vec3 way, int out, int degrees) {
        return from.add(way.yRot((float) Math.toRadians(degrees)).scale(out));
    }

    private static Trip.Station station(Land land, Vec3 at, Direction facing) {
        return new Trip.Station(BlockPos.containing(at.x, land.surface(at), at.z), facing, false);
    }

    private record Place(Vec3 at, int spread) {}

    private static List<Trip.Station> flat(Land land, Vec3 from, Vec3 way, int ahead, int half) {
        Direction facing = Direction.getNearest(way.x, 0, way.z);
        List<Place> places = new ArrayList<>();
        for (int out = ahead; out < ahead + SPAN; out += STEP * 2) {
            for (int degrees : new int[] {0, 10, -10, 20, -20}) {
                Vec3 at = spot(from, way, out, degrees);
                places.add(new Place(at, land.spread((int) at.x, (int) at.z, half)));
            }
        }
        return places.stream().filter(place -> place.spread() <= GENTLE * 2).sorted(Comparator.comparingInt(Place::spread))
                .filter(place -> land.dry((int) place.at().x, (int) place.at().z, half)).limit(CANDIDATES).map(place -> station(land, place.at(), facing)).toList();
    }

    private static List<Trip.Station> crossings(Land land, Vec3 from, Vec3 way, int ahead) {
        Direction axis = Direction.getNearest(way.x, 0, way.z);
        Vec3 along = Vec3.atLowerCornerOf(axis.getNormal());
        List<Trip.Station> found = new ArrayList<>();
        for (int degrees : new int[] {0, 8, -8, 16, -16, 24, -24}) {
            for (int out = ahead; out < ahead + SPAN && found.size() < CANDIDATES; out += STEP) {
                Vec3 bank = spot(from, way, out, degrees);
                if (land.wet(bank) || !land.wet(bank.add(along.scale(STEP)))) {
                    continue;
                }
                for (int cells = 2; cells <= WIDEST; cells++) {
                    Vec3 other = bank.add(along.scale(STEP * cells));
                    if (!land.wet(other)) {
                        Vec3 middle = bank.add(along.scale(STEP * cells / 2.0));
                        if (Math.abs(land.surface(bank) - land.surface(other)) <= BANKS && !land.sea((int) middle.x, (int) middle.z)) {
                            found.add(station(land, middle, axis));
                        }
                        break;
                    }
                }
            }
        }
        return found;
    }

    private static List<Trip.Station> hills(Land land, Vec3 from, Vec3 way, int ahead) {
        int aside = Balance.get().trip().asideDegrees();
        List<Vec3> spots = new ArrayList<>();
        for (int out = ahead; out < ahead + SPAN / 2; out += STEP * 2) {
            for (int degrees = -aside; degrees <= aside; degrees += 5) {
                if (Math.abs(degrees) >= aside / 2) {
                    spots.add(spot(from, way, out, degrees));
                }
            }
        }
        return spots.stream().sorted(Comparator.comparingInt((Vec3 at) -> land.surface(at)).reversed())
                .filter(at -> land.spread((int) at.x, (int) at.z, STEP) <= GENTLE + 1 && land.dry((int) at.x, (int) at.z, STEP)).limit(CANDIDATES)
                .map(at -> station(land, at, Direction.getNearest(at.x - from.x, 0, at.z - from.z))).toList();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        before.clear();
        heading.clear();
        land = null;
        late = 0;
        others.clear();
        search = null;
        searched.clear();
        spoiled.clear();
    }
}
