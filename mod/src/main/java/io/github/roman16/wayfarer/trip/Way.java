package io.github.roman16.wayfarer.trip;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Town;
import io.github.roman16.wayfarer.village.Village;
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
    private static final int HEAD_EARLY = 256;
    private static final int HEAD_LAST = 48;
    private static final int LATEST = 4;
    private static final int LOADED_BLOCKS = 64;
    private static final int MOVED_BLOCKS = 24;
    private static final int NEAR_GOAL = 512;
    private static final int REMEMBER_TICKS = 200;
    private static final int SLOPING = 12;
    private static final int SPAN = 256;
    private static final int STEP = 8;
    private static final int STREET_HALF = 40;
    private static final int[] TURNS = {0, 40, -40, 80, -80, 120, -120};
    private static final int VILLAGE_HALF = 40;
    private static final int VILLAGE_LOADED = 112;
    private static final int VILLAGE_STEEP = 18;
    private static final int WIDEST = 3;
    private static final Map<UUID, Vec3> before = new HashMap<>();
    private static final Map<UUID, Vec3> heading = new HashMap<>();
    private static final Map<UUID, Vec3> searched = new HashMap<>();
    private static final Deque<Trip.Station> others = new ArrayDeque<>();
    private static Deque<BlockPos> heads;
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
            dig(level, players);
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
            if (waiting.isEmpty() || !ready(level, waiting.get().at(), kind == Trip.Kind.VILLAGE ? VILLAGE_LOADED : LOADED_BLOCKS)) {
                continue;
            }
            Trip.Station station = waiting.get();
            boolean seen = inSight(level, players, kind, station.at());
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
        BlockPos at = station.at();
        switch (kind) {
            case TOWER -> Tower.raise(level, station);
            case AGREEMENT -> at = Agreement.raise(level, station);
            case ARCHER -> at = Treetops.raise(level, station);
            case BRIDGE -> Bridge.raise(level, station);
            case CELLAR -> at = Cellar.raise(level, station);
            case CIRCLE -> at = StoneCircle.raise(level, station);
            case COUNT -> at = Doors.raise(level, station);
            case DRAWING -> at = Ruin.raise(level, station);
            case EMBERS -> at = Embers.raise(level, station);
            case FEVER -> at = Sickroom.raiseHome(level, station);
            case FRIEND -> at = Nightwalk.raise(level, station);
            case GIANT -> at = GiantRuin.raise(level, station);
            case GRAVE -> Grave.raise(level, station);
            case HEALER -> at = Sickroom.raiseHealers(level, station);
            case KING -> at = Ford.raise(level, station);
            case MEADOW -> at = Meadow.raise(level, station);
            case NEST -> at = Nest.raise(level, station);
            case RAVEN -> Hut.raise(level, station);
            case SISTERS -> at = TollGate.raise(level, station);
            case SMITHY -> at = Smithy.raise(level, station);
            case STAGE -> Players.raise(level, station);
            case VILLAGE -> at = Village.settle(level, at, station.facing().getOpposite());
        }
        trip.station(kind, new Trip.Station(at, station.facing(), true));
        Holes.show(level.getServer());
        late = 0;
        others.clear();
        LOGGER.info("the {} stands at {}", kind, station.at().toShortString());
    }

    private static boolean inSight(ServerLevel level, List<ServerPlayer> players, Trip.Kind kind, BlockPos at) {
        int reach = kind == Trip.Kind.VILLAGE ? VILLAGE_HALF : 0;
        return players.stream().anyMatch(player -> apart(player.blockPosition(), at) < seen(level) + reach);
    }

    private static void dig(ServerLevel level, List<ServerPlayer> players) {
        Forest forest = Forest.of(level.getServer());
        if (forest.headRaised() || forest.site().isEmpty() || search != null) {
            return;
        }
        Town.Site site = forest.site().get();
        if (players.stream().allMatch(player -> apart(player.blockPosition(), site.middle()) > ahead(level) + HEAD_EARLY)) {
            return;
        }
        if (ready(level, head(level, site))) {
            enter(level, site);
        }
    }

    static BlockPos head(ServerLevel level, Town.Site site) {
        if (heads == null) {
            heads = new ArrayDeque<>(Mine.spots(land(level), site).stream().map(Mine.Spot::at).toList());
        }
        return heads.isEmpty() ? site.middle().relative(site.gate(), HEAD_LAST) : heads.peek();
    }

    static void enter(ServerLevel level, Town.Site site) {
        BlockPos at = head(level, site);
        Optional<String> refused = Site.refused(level, at, Mine.HEAD_BLOCKS, Mine.HEAD_STEEP);
        if (refused.isPresent() && !heads.isEmpty()) {
            LOGGER.info("the mine's entrance looks for another place than {}: {}", at.toShortString(), refused.get());
            heads.poll();
            return;
        }
        Mine.raise(level, site, at);
        LOGGER.info("the mine's entrance stands at {}", at.toShortString());
    }

    static boolean ready(ServerLevel level, BlockPos at) {
        return ready(level, at, LOADED_BLOCKS);
    }

    private static boolean ready(ServerLevel level, BlockPos at, int blocks) {
        ChunkPos chunk = new ChunkPos(at);
        level.getChunkSource().addRegionTicket(TICKET, chunk, blocks / CHUNK + 1, chunk);
        return Land.loaded(level, at, blocks);
    }

    private static double gap(Trip trip, BlockPos goal, int stations) {
        return (apart(trip.setOut(), goal) - Balance.get().trip().firstBlocks()) / stations - SPAN / 2.0;
    }

    private static void next(ServerLevel level, Trip trip, ServerPlayer player) {
        Balance.Trip balance = Balance.get().trip();
        int walk = Regions.done(level.getServer());
        List<Trip.Kind> ahead = Trip.Kind.onWalk(walk, trip.said("book.read"));
        Optional<Trip.Kind> kind = ahead.stream().filter(each -> trip.station(each).isEmpty()).findFirst();
        boolean waiting = ahead.stream().anyMatch(each -> trip.station(each).filter(station -> !station.raised()).isPresent());
        BlockPos at = player.blockPosition();
        Optional<BlockPos> goal = Beams.goal(player);
        int out = ahead(level);
        if (search != null || kind.isEmpty() || waiting || goal.isEmpty() || apart(at, goal.get()) < NEAR_GOAL + out
                || Optional.ofNullable(searched.get(player.getUUID())).filter(last -> last.closerThan(player.position(), AGAIN_BLOCKS)).isPresent()) {
            return;
        }
        double gap = gap(trip, goal.get(), walk == 0 ? ahead.size() : (int) ahead.stream().filter(each -> trip.station(each).isEmpty()).count() + 1);
        boolean far = apart(at, trip.setOut()) >= balance.firstBlocks() - out
                && Arrays.stream(Trip.Kind.values()).flatMap(each -> trip.station(each).stream()).allMatch(station -> apart(at, station.at()) >= gap - out);
        Vec3 beam = flat(Vec3.atCenterOf(goal.get()).subtract(player.position()));
        Vec3 way = heading.getOrDefault(player.getUUID(), Vec3.ZERO);
        if (!far || way.dot(beam) < TOWARDS_BEAM) {
            return;
        }
        searched.put(player.getUUID(), player.position());
        Land land = land(level);
        Vec3 from = player.position();
        search = new Search(kind.get(), player.getScoreboardName(), CompletableFuture.supplyAsync(() -> find(land, kind.get(), from, way, out + late * AGAIN_BLOCKS), Util.backgroundExecutor()));
    }

    private static void choose(ServerLevel level, Trip trip, Search search, List<ServerPlayer> players) {
        Balance.Trip balance = Balance.get().trip();
        others.clear();
        try {
            List<BlockPos> beams = Regions.all(level.getServer()).stream().flatMap(region -> region.beam().stream()).toList();
            List<BlockPos> built = Stream.concat(Stream.of(trip.begin()), Arrays.stream(Trip.Kind.values()).flatMap(each -> trip.station(each).stream()).map(Trip.Station::at)).toList();
            search.found().join().stream().filter(station -> beams.stream().allMatch(beam -> apart(station.at(), beam) >= NEAR_GOAL))
                    .filter(station -> built.stream().allMatch(other -> apart(station.at(), other) >= balance.firstBlocks() / 2.0)).forEach(others::add);
        } catch (CompletionException exception) {
            LOGGER.error("the search for the {}'s place failed: {}", search.kind(), exception.getCause().toString());
        }
        take(level, trip, search.kind(), players);
    }

    private static void take(ServerLevel level, Trip trip, Trip.Kind kind, List<ServerPlayer> players) {
        while (!others.isEmpty()) {
            Trip.Station station = others.poll();
            if (!inSight(level, players, kind, station.at())) {
                trip.station(kind, station);
                LOGGER.info("the {} goes up at {}", kind, station.at().toShortString());
                return;
            }
        }
    }

    static List<Trip.Station> find(Land land, Trip.Kind kind, Vec3 from, Vec3 way, int ahead) {
        return switch (kind) {
            case ARCHER -> flat(land, from, way, ahead, STEP, SLOPING).stream().filter(station -> land.wooded(station.at().getX(), station.at().getZ())).toList();
            case CELLAR -> flat(land, from, way, ahead, CREEK_HALF).stream().sorted(Comparator.comparing((Trip.Station station) -> !land.wooded(station.at().getX(), station.at().getZ()))).toList();
            case AGREEMENT, DRAWING, EMBERS, FRIEND, RAVEN, TOWER -> flat(land, from, way, ahead, STEP);
            case FEVER, HEALER, STAGE -> flat(land, from, way, ahead, CREEK_HALF);
            case CIRCLE -> flat(land, from, way, ahead, CREEK_HALF).stream().sorted(Comparator.comparing((Trip.Station station) -> !land.open(station.at().getX(), station.at().getZ()))).toList();
            case GIANT, MEADOW -> flat(land, from, way, ahead, CREEK_HALF).stream().sorted(Comparator.comparing((Trip.Station station) -> !land.open(station.at().getX(), station.at().getZ()))).toList();
            case BRIDGE, KING -> Stream.concat(crossings(land, from, way, ahead).stream(), flat(land, from, way, ahead, CREEK_HALF).stream()).toList();
            case GRAVE -> hills(land, from, way, ahead);
            case SMITHY -> flat(land, from, way, ahead, STEP);
            case COUNT -> flat(land, from, way, ahead + STREET_HALF, STREET_HALF, SLOPING).stream().sorted(Comparator.comparing((Trip.Station station) -> !land.open(station.at().getX(), station.at().getZ()))).toList();
            case NEST, SISTERS -> flat(land, from, way, ahead, CREEK_HALF, SLOPING);
            case VILLAGE -> flat(land, from, way, ahead + VILLAGE_HALF * 2, VILLAGE_HALF, VILLAGE_STEEP).stream().sorted(Comparator.comparing((Trip.Station station) -> !land.open(station.at().getX(), station.at().getZ()))).toList();
        };
    }

    static CompletableFuture<List<Trip.Station>> lonely(ServerLevel level, BlockPos home, int far, List<BlockPos> tried) {
        Trip trip = Trip.of(level.getServer());
        List<BlockPos> beams = Regions.all(level.getServer()).stream().flatMap(region -> region.beam().stream()).toList();
        List<BlockPos> built = Arrays.stream(Trip.Kind.values()).flatMap(each -> trip.station(each).stream()).map(Trip.Station::at).toList();
        Vec3 from = Vec3.atCenterOf(home);
        Optional<BlockPos> goal = Regions.all(level.getServer()).stream().filter(region -> region.lit(level.getDayTime())).flatMap(region -> region.beam().stream()).min(Comparator.comparingDouble(beam -> apart(beam, home)));
        Vec3 away = flat(from.subtract(Vec3.atCenterOf(goal.orElse(trip.begin()))));
        Land land = land(level);
        return CompletableFuture.supplyAsync(() -> Arrays.stream(TURNS).boxed().flatMap(turn -> find(land, Trip.Kind.HEALER, from, away.yRot((float) Math.toRadians(turn)), far - SPAN / 2).stream())
                .filter(station -> beams.stream().allMatch(beam -> apart(station.at(), beam) >= NEAR_GOAL) && built.stream().allMatch(other -> apart(station.at(), other) >= NEAR_GOAL / 2.0) && tried.stream().noneMatch(other -> apart(station.at(), other) < STEP)).limit(1).toList(), Util.backgroundExecutor());
    }

    private static Vec3 spot(Vec3 from, Vec3 way, int out, int degrees) {
        return from.add(way.yRot((float) Math.toRadians(degrees)).scale(out));
    }

    private static Trip.Station station(Land land, Vec3 at, Direction facing) {
        return new Trip.Station(BlockPos.containing(at.x, land.surface(at), at.z), facing, false);
    }

    private record Place(Vec3 at, int spread) {}

    private static List<Trip.Station> flat(Land land, Vec3 from, Vec3 way, int ahead, int half) {
        return flat(land, from, way, ahead, half, GENTLE * 2);
    }

    private static List<Trip.Station> flat(Land land, Vec3 from, Vec3 way, int ahead, int half, int steepest) {
        Direction facing = Direction.getNearest(way.x, 0, way.z);
        List<Place> places = new ArrayList<>();
        for (int out = ahead; out < ahead + SPAN; out += STEP * 2) {
            for (int degrees : new int[] {0, 10, -10, 20, -20}) {
                Vec3 at = spot(from, way, out, degrees);
                places.add(new Place(at, land.spread((int) at.x, (int) at.z, half)));
            }
        }
        return places.stream().filter(place -> place.spread() <= steepest).sorted(Comparator.comparingInt(Place::spread))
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
        heads = null;
        land = null;
        late = 0;
        others.clear();
        search = null;
        searched.clear();
    }
}
