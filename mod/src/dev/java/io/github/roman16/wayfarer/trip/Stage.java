package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Pretend;
import io.github.roman16.wayfarer.burned.BurnedTown;
import io.github.roman16.wayfarer.burned.Cinders;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.castle.Heralds;
import io.github.roman16.wayfarer.coast.Cliffs;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.desert.Sands;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import io.github.roman16.wayfarer.dragon.NearDragon;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.end.Curtains;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.end.Recaps;
import io.github.roman16.wayfarer.jungle.Jungle;
import io.github.roman16.wayfarer.jungle.Paths;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.people.Acquaintances;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.snow.Drifts;
import io.github.roman16.wayfarer.snow.Snow;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.town.Drafts;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Town;
import io.github.roman16.wayfarer.village.Mayors;
import io.github.roman16.wayfarer.village.Village;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Stage {
    public static final int AFTERNOON = 6000;
    public static final int APART = 512;
    public static final int NIGHT = 18000;
    private static final int GROUND = -61;
    private static final int HILL = 20;
    private static final int HILL_WIDE = 52;
    private static final int LOADED = 9;
    private static final int LONG = 6000;
    private static final int LOOK = 160;
    private static final int NAMES = 1_000_000_000;
    private static final Duration PATIENCE = Duration.ofSeconds(30);
    private static final int VIEW = 8;
    private static int stages;

    private final List<Runnable> each = new ArrayList<>();
    public final GameTestHelper helper;
    private final List<Later> later = new ArrayList<>();
    public final ServerLevel level;
    public final BlockPos middle;
    public final List<ServerPlayer> players = new ArrayList<>();
    private int lifted;
    private final String run = Long.toString(System.nanoTime() % NAMES, Character.MAX_RADIX);
    public final Acquaintances acquaintances = new Acquaintances();
    public final BurnedTown burned = new BurnedTown();
    public final Castle castle = new Castle();
    public final Coast coast = new Coast();
    public final Desert desert = new Desert();
    public final Ending ending = new Ending();
    public final Forest forest = new Forest();
    public final Jungle jungle = new Jungle();
    public final Mountains mountains = new Mountains();
    public final Patient patient = new Patient();
    public final Recaps recaps = new Recaps();
    public final Snow snow = new Snow();
    public final Trip trip = new Trip();
    public final Truth truth = new Truth();
    public final Village village = new Village();

    public Stage(GameTestHelper helper, int time) {
        this.level = helper.getLevel();
        this.middle = new BlockPos(APART * 8, GROUND, ++stages * APART * 4);
        List.copyOf(level.getServer().getPlayerList().getPlayers()).forEach(player -> player.connection.disconnect(Component.literal("the test before this one is over")));
        Talks.silence();
        TollGate.forget();
        Drafts.forget();
        Evenings.stopped(null);
        Fever.forget();
        Guards.forget();
        Nightwalk.forget();
        Runaways.forget();
        Scenes.stopped(null);
        Cinders.forget();
        Heralds.forget();
        Cliffs.forget();
        Curtains.forget();
        Drifts.forget();
        Mayors.forget();
        Sands.forget();
        Paths.forget();
        Players.stopped(null);
        Walks.stopped(null);
        List<Entity> left = new ArrayList<>();
        level.getEntities().getAll().forEach(left::add);
        left.forEach(entity -> {
            if (entity instanceof Mob || entity instanceof ItemEntity || entity instanceof PassingDragon || entity instanceof Scorch || entity instanceof NearDragon || entity instanceof FlownDragon) {
                entity.discard();
            }
        });
        level.getServer().getPlayerList().setViewDistance(VIEW);
        level.setDayTime(time);
        level.setWeatherParameters(LONG, 0, false, false);
        level.setRainLevel(0);
        level.updateSkyBrightness();
        load(middle);
        level.getServer().overworld().getDataStorage().set(Trip.NAME, trip);
        level.getServer().overworld().getDataStorage().set(Acquaintances.NAME, acquaintances);
        level.getServer().overworld().getDataStorage().set(BurnedTown.NAME, burned);
        level.getServer().overworld().getDataStorage().set(Castle.NAME, castle);
        level.getServer().overworld().getDataStorage().set(Coast.NAME, coast);
        level.getServer().overworld().getDataStorage().set(Desert.NAME, desert);
        level.getServer().overworld().getDataStorage().set(Ending.NAME, ending);
        level.getServer().overworld().getDataStorage().set(Forest.NAME, forest);
        level.getServer().overworld().getDataStorage().set(Jungle.NAME, jungle);
        level.getServer().overworld().getDataStorage().set(Mountains.NAME, mountains);
        level.getServer().overworld().getDataStorage().set(Patient.NAME, patient);
        level.getServer().overworld().getDataStorage().set(Recaps.NAME, recaps);
        level.getServer().overworld().getDataStorage().set(Snow.NAME, snow);
        level.getServer().overworld().getDataStorage().set(Truth.NAME, truth);
        level.getServer().overworld().getDataStorage().set(Village.NAME, village);
        trip.begin(middle.above());
        trip.evening(Trip.Evening.BURIED);
        forest.settle(new Town.Site(middle.offset(APART * 4, 0, 0), Direction.NORTH));
        this.helper = helper;
        helper.startSequence().thenExecuteFor(Integer.MAX_VALUE / 2, this::tick);
    }

    private void tick() {
        for (ServerPlayer player : List.copyOf(players)) {
            level.getChunkSource().move(player);
            player.doTick();
        }
        List.copyOf(each).forEach(Runnable::run);
        for (Later task : List.copyOf(later)) {
            if (--task.ticks <= 0) {
                later.remove(task);
                task.what.run();
            }
        }
        if (helper.getTick() >= helper.testInfo.getTimeoutTicks() - 1) {
            helper.fail("it never came to its end: " + players.stream().map(player -> player.getScoreboardName() + " at " + player.blockPosition().subtract(middle).toShortString() + " heard " + heard(player) + " and was offered " + offered(player)).toList());
        }
    }

    public void each(Runnable what) {
        each.add(what);
    }

    public void until(Runnable proof) {
        each(() -> {
            try {
                proof.run();
            } catch (GameTestAssertException missing) {
                if (helper.getTick() >= helper.testInfo.getTimeoutTicks() - 1) {
                    throw missing;
                }
                return;
            }
            helper.succeed();
        });
    }

    public void when(BooleanSupplier so, Runnable what) {
        AtomicBoolean done = new AtomicBoolean();
        each(() -> {
            if (!done.get() && so.getAsBoolean()) {
                done.set(true);
                what.run();
            }
        });
    }

    public String named(String name) {
        return name + run;
    }

    public void after(int ticks, Runnable what) {
        later.add(new Later(ticks, what));
    }

    public void load(BlockPos around) {
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(around), LOADED).toList();
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        long until = System.nanoTime() + PATIENCE.toNanos();
        while (!chunks.stream().allMatch(chunk -> level.isPositionEntityTicking(chunk.getWorldPosition()))) {
            if (!level.getChunkSource().pollTask()) {
                LockSupport.parkNanos(Duration.ofMillis(1).toNanos());
            }
            if (System.nanoTime() > until) {
                throw new IllegalStateException("the land around " + around.toShortString() + " did not load");
            }
        }
    }

    public Vec3 at(double x, double z) {
        return Vec3.atBottomCenterOf(middle.above(1 + lifted)).add(x, 0, z);
    }

    public ServerPlayer player(String name, Vec3 at, float yaw) {
        long time = level.getDayTime();
        ServerPlayer player = Pretend.player(level.getServer(), named(name));
        level.setDayTime(time);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.x, at.y, at.z, yaw, 0);
        players.add(player);
        Pretend.told(player).clear();
        return player;
    }

    Trip.Station hill() {
        lifted = HILL;
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-HILL_WIDE, 1, -HILL_WIDE), middle.offset(HILL_WIDE, HILL, HILL_WIDE))) {
            level.setBlock(at, (at.getY() == middle.getY() + HILL ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), Works.FLAGS);
        }
        return new Trip.Station(middle.above(HILL), Direction.EAST, false);
    }

    public BlockPos ford() {
        Trip.Station place = hill();
        trip.station(Trip.Kind.KING, new Trip.Station(Ford.raise(level, place), place.facing(), true));
        return trip.ford().orElseThrow();
    }

    public BlockPos meadow() {
        Trip.Station place = hill();
        BlockPos hole = Meadow.raise(level, place);
        trip.station(Trip.Kind.MEADOW, new Trip.Station(hole, place.facing(), true));
        return hole;
    }

    public void rests(ServerPlayer player, BlockPos fire) {
        trip.fire(player.getUUID(), fire);
    }

    public BlockPos wakes(ServerPlayer player) {
        return trip.fire(player.getUUID()).orElseThrow();
    }

    Trip.Station station(Trip.Kind kind, Direction facing) {
        Trip.Station station = new Trip.Station(middle, facing, true);
        trip.station(kind, station);
        return station;
    }

    public <T extends Entity> List<T> near(Class<T> kind) {
        return level.getEntitiesOfClass(kind, new AABB(middle).inflate(LOOK), Entity::isAlive);
    }

    public <T extends Entity> List<T> near(ServerLevel where, Class<T> kind, Vec3 at) {
        return where.getEntitiesOfClass(kind, AABB.ofSize(at, LOOK, LOOK, LOOK), Entity::isAlive);
    }

    public Person person(Person.Who who) {
        return near(Person.class).stream().filter(person -> person.who() == who).findFirst().orElse(null);
    }

    private static final class Later {
        private final Runnable what;
        private int ticks;

        Later(int ticks, Runnable what) {
            this.ticks = ticks;
            this.what = what;
        }
    }

    public static List<String> heard(ServerPlayer player) {
        return Pretend.told(player).stream().filter(Talks.Heard.class::isInstance).map(Talks.Heard.class::cast).map(line -> key(line.text())).toList();
    }

    public static String key(Component text) {
        return text.getContents() instanceof TranslatableContents words ? words.getKey() : text.getString();
    }

    public static List<String> offered(ServerPlayer player) {
        return Pretend.told(player).stream().filter(Talks.Offered.class::isInstance).map(Talks.Offered.class::cast).reduce((first, last) -> last)
                .map(offered -> offered.answers().stream().map(Stage::key).toList()).orElse(List.of());
    }

    public static int count(Player player, Item item) {
        return player.getInventory().countItem(item);
    }

    public static boolean free(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty() || level.getBlockState(at).getBlock() instanceof DoorBlock;
    }

    public static boolean stands(ServerLevel level, BlockPos feet) {
        return free(level, feet) && free(level, feet.above()) && !free(level, feet.below());
    }
}
