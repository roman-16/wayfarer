package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Folk {
    static final int SUPPER = 11600;
    static final int BED = 13800;
    private static final double MOUTH = Hollow.RADIUS * 0.9;
    private static final double RUN_PACE = 1.6;
    private static final double SEAT = 0.5;
    private static final double SNAP_BLOCKS = 1.6;
    private static final double WALK_PACE = 0.95;
    private static final double WATCH_APART = 1.8;
    private static final double WATCH_BACK = 9;
    private static final int CALM_BLOCKS = 48;
    private static final int CATCH_TICKS = 400;
    private static final int CHECK_TICKS = 10;
    private static final int FIRE_RING = 3;
    private static final int HOP = 12;
    private static final int MORNING = 23600;
    private static final int NEAR_BLOCKS = 128;
    private static final int STUCK_TICKS = 160;
    private static final int TEND_TICKS = 100;
    private static final int UNSEEN_BLOCKS = 40;
    private static final Map<UUID, Stuck> stuck = new HashMap<>();

    private Folk() {}

    enum Rest {
        SITS,
        SLEEPS,
        STANDS
    }

    record Spot(Vec3 at, float yaw, Rest rest) {
        static Spot standing(BlockPos at, Direction looks) {
            return new Spot(Vec3.atBottomCenterOf(at), looks.toYRot(), Rest.STANDS);
        }
    }

    private record Stuck(Vec3 goal, double left, int since) {}

    static long time(ServerLevel level) {
        return Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
    }

    static List<Person> all(ServerLevel level, Hollow hollow) {
        AABB around = new AABB(hollow.middle()).minmax(new AABB(hollow.cliff())).inflate(NEAR_BLOCKS / 2.0);
        return level.getEntitiesOfClass(Person.class, around, person -> person.isAlive() && person.who().fishes());
    }

    static Optional<Person> find(ServerLevel level, Hollow hollow, Who who) {
        return all(level, hollow).stream().filter(person -> person.who() == who).findFirst();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Coast coast = Coast.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || !coast.made()) {
            return;
        }
        ServerLevel level = server.overworld();
        Hollow hollow = coast.hollow().orElseThrow();
        if (!Harbour.visited(level, hollow, NEAR_BLOCKS)) {
            return;
        }
        if (server.getTickCount() % TEND_TICKS == 0) {
            Harbour.tend(level, hollow);
        }
        if (!Stream.of(hollow.middle(), hollow.cliff()).allMatch(at -> level.areEntitiesLoaded(ChunkPos.asLong(at)) && level.isPositionEntityTicking(at))) {
            return;
        }
        Map<Who, List<Person>> here = new EnumMap<>(Who.class);
        all(level, hollow).forEach(person -> here.computeIfAbsent(person.who(), who -> new ArrayList<>()).add(person));
        for (Family family : Family.values()) {
            for (Who who : family.folk()) {
                Spot spot = spot(level, coast, hollow, who);
                List<Person> known = here.getOrDefault(who, List.of());
                if (known.isEmpty()) {
                    Works.spawn(level, Things.PERSON.get(), spot.at(), spot.yaw(), person -> person.who(who));
                    continue;
                }
                Person person = known.stream().min(Comparator.comparingDouble(each -> each.distanceToSqr(spot.at()))).orElseThrow();
                known.stream().filter(other -> other != person).forEach(Folk::leave);
                step(level, coast, hollow, person, spot);
            }
        }
        catches(level, coast, hollow, here.getOrDefault(Who.FISHERWOMAN, List.of()));
        Speech.moments(level, coast, hollow);
    }

    private static BlockPos ground(ServerLevel level, BlockPos near) {
        return Land.ground(level, near.getX(), near.getZ()).above();
    }

    private static Spot seat(ServerLevel level, BlockPos at, Direction looks) {
        boolean chair = level.getBlockState(at).getBlock() instanceof StairBlock;
        return new Spot(Vec3.atBottomCenterOf(at).add(0, chair ? SEAT : 0, 0), looks.toYRot(), Rest.SITS);
    }

    private static Spot byTheFire(ServerLevel level, Hollow hollow, Who who) {
        List<Who> folk = Family.everyone();
        int index = folk.indexOf(who);
        double angle = Math.PI * 2 * (index + 0.5) / folk.size();
        BlockPos fire = Harbour.cliffFire(level, hollow);
        BlockPos near = fire.offset((int) Math.round(Math.cos(angle) * FIRE_RING), 0, (int) Math.round(Math.sin(angle) * FIRE_RING));
        BlockPos at = ground(level, near);
        return new Spot(Vec3.atBottomCenterOf(at), (float) Math.toDegrees(Math.atan2(at.getX() - fire.getX(), fire.getZ() - at.getZ())), Rest.SITS);
    }

    private static Spot watching(ServerLevel level, Hollow hollow, Who who) {
        List<Who> folk = Family.everyone();
        Vec3 near = hollow.line(hollow.shore() + WATCH_BACK, (folk.indexOf(who) - folk.size() / 2) * WATCH_APART);
        BlockPos at = ground(level, BlockPos.containing(near));
        Vec3 sea = hollow.line(0, 0).subtract(near);
        return new Spot(Vec3.atBottomCenterOf(at), (float) Math.toDegrees(Math.atan2(-sea.x, sea.z)), Rest.STANDS);
    }

    private static Optional<Spot> inBed(ServerLevel level, BlockPos head) {
        BlockState bed = level.getBlockState(head);
        boolean lent = level.players().stream().anyMatch(player -> player.getSleepingPos().filter(head::equals).isPresent());
        return bed.getBlock() instanceof BedBlock && !lent ? Optional.of(new Spot(Vec3.atBottomCenterOf(head).add(0, 0.5625, 0), 0, Rest.SLEEPS)) : Optional.empty();
    }

    static Spot spot(ServerLevel level, Coast coast, Hollow hollow, Who who) {
        long time = time(level);
        Family family = Family.of(who);
        int place = family.folk().indexOf(who);
        boolean evening = time >= SUPPER && time < BED;
        boolean night = time >= BED && time < MORNING;
        Optional<Coast.Home> home = coast.home(family);
        if (coast.falling() && coast.moved(family)) {
            return watching(level, hollow, who);
        }
        if (coast.falling() || coast.drowned() && (home.isEmpty() || !Trip.of(level.getServer()).said("coast.after"))) {
            return byTheFire(level, hollow, who);
        }
        if (home.isPresent()) {
            if (night) {
                Optional<Spot> bed = home.get().beds().size() > place ? inBed(level, home.get().beds().get(place)) : Optional.empty();
                return bed.orElseGet(() -> byTheFire(level, hollow, who));
            }
            if (evening) {
                return byTheFire(level, hollow, who);
            }
            BlockPos step = home.get().step().relative(home.get().out().getClockWise(), place * 2 - family.beds() + 1);
            return Spot.standing(ground(level, step), home.get().out());
        }
        boolean guides = who == Who.MEASURER && Moving.begun();
        if (who == Who.MEASURER && !coast.plots().isEmpty() && (guides || !evening && !night)) {
            BlockPos plot = coast.plots().get((int) (time / 3000) % coast.plots().size());
            return Spot.standing(ground(level, plot.offset(0, 0, Harbour.PLOT_WIDE + 1)), Direction.NORTH);
        }
        if (night) {
            return inBed(level, bunk(hollow, family, place)).orElseGet(() -> day(level, hollow, who));
        }
        return evening ? atTable(level, hollow, who) : day(level, hollow, who);
    }

    private static BlockPos bunk(Hollow hollow, Family family, int place) {
        return switch (family) {
            case BUILDERS -> Harbour.builders(hollow).at(place - 2, 0, -2);
            case CHILDS -> place == 2 ? Harbour.childs(hollow).at(-2, 0, -1) : Harbour.childs(hollow).at(place * 4 - 2, 0, -4);
            case HERS -> Harbour.hers(hollow).at(place * 4 - 2, 0, 1);
            case TWINS -> Harbour.twins(hollow).at(place * 4 - 2, 0, -3);
        };
    }

    private static Spot atTable(ServerLevel level, Hollow hollow, Who who) {
        int index = Family.everyone().indexOf(who);
        int side = index % 2 == 0 ? 1 : -1;
        Frame square = Harbour.square(hollow);
        return seat(level, square.at(side * 2, 0, index / 2 - 2), side > 0 ? square.left() : square.right());
    }

    static Spot kitchen(Hollow hollow) {
        Frame boat = Harbour.hers(hollow);
        return Spot.standing(boat.at(0, 0, -2), boat.back());
    }

    private static Spot day(ServerLevel level, Hollow hollow, Who who) {
        Frame square = Harbour.square(hollow);
        return switch (who) {
            case BOATBUILDER -> Spot.standing(Harbour.builders(hollow).at(8, 0, 0), Harbour.builders(hollow).left());
            case CHILD -> Spot.standing(square.at((int) hollow.wall(square.right()) - 3, 0, 2), square.right());
            case COOK -> Spot.standing(Harbour.fire(hollow).relative(square.back(), 2), square.front());
            case FISHERMAN -> {
                Vec3 mouth = hollow.line(Hollow.RADIUS - 4, 2);
                yield Spot.standing(BlockPos.containing(mouth), square.front());
            }
            case FISHERWOMAN -> kitchen(hollow);
            case NET_MENDER -> Spot.standing(Harbour.childs(hollow).at(5, 0, -1), Harbour.childs(hollow).right());
            case OLDER_TWIN -> Spot.standing(Harbour.twins(hollow).at(3, 0, 9), Harbour.twins(hollow).right());
            case YOUNGER_TWIN -> Spot.standing(Harbour.twins(hollow).at(5, 0, 9), Harbour.twins(hollow).left());
            default -> byTheFire(level, hollow, who);
        };
    }

    private static void step(ServerLevel level, Coast coast, Hollow hollow, Person person, Spot spot) {
        if (Talks.about(person)) {
            person.getNavigation().stop();
            return;
        }
        Vec3 off = person.position().subtract(spot.at());
        boolean there = off.horizontalDistance() < 0.4 && Math.abs(off.y) < 1.3;
        if (person.isSleeping()) {
            if (spot.rest() == Rest.SLEEPS && off.horizontalDistance() < SNAP_BLOCKS) {
                return;
            }
            person.stopSleeping();
        }
        boolean close = off.horizontalDistance() < SNAP_BLOCKS && Math.abs(off.y) < 2;
        boolean unseen = level.getNearestPlayer(person, UNSEEN_BLOCKS) == null && level.getNearestPlayer(spot.at().x, spot.at().y, spot.at().z, UNSEEN_BLOCKS, false) == null;
        if (there || close || unseen) {
            settle(level, person, spot, there);
            return;
        }
        person.posture(Person.Posture.STANDING);
        Family family = Family.of(person.who());
        if (coast.moved(family) && !coast.taken() && person.getMainHandItem().isEmpty() && hollow.along(person.getX(), person.getZ()) < hollow.length()) {
            carry(person);
        }
        Vec3 to = hop(level, hollow, person.position(), spot.at());
        Stuck last = stuck.get(person.getUUID());
        int now = level.getServer().getTickCount();
        double left = person.position().distanceTo(spot.at());
        if (last == null || !last.goal().equals(spot.at()) || left < last.left() - 1) {
            stuck.put(person.getUUID(), new Stuck(spot.at(), left, now));
        } else if (now - last.since() > STUCK_TICKS) {
            stuck.remove(person.getUUID());
            person.teleportTo(to.x, to.y, to.z);
            return;
        }
        if (person.getNavigation().isDone() || person.tickCount % (CHECK_TICKS * 4) < CHECK_TICKS) {
            person.getNavigation().moveTo(to.x, to.y, to.z, coast.falling() ? RUN_PACE : WALK_PACE);
        }
    }

    private static void leave(Person person) {
        if (person.isSleeping()) {
            person.stopSleeping();
        }
        person.discard();
    }

    private static void carry(Person person) {
        ItemStack thing = new ItemStack(switch (person.who()) {
            case BOATBUILDER -> Items.IRON_AXE;
            case CHILD -> Items.TROPICAL_FISH_BUCKET;
            case COOK -> Items.CAULDRON;
            case FISHERWOMAN -> Items.FISHING_ROD;
            case MEASURER -> Items.STRING;
            case OLDER_TWIN -> Items.RED_BED;
            case YOUNGER_TWIN -> Items.BLUE_BED;
            default -> Items.CHEST;
        });
        person.setItemSlot(EquipmentSlot.MAINHAND, thing);
        person.setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    private static void settle(ServerLevel level, Person person, Spot spot, boolean there) {
        person.getNavigation().stop();
        stuck.remove(person.getUUID());
        if (!there || person.posture() != Person.Posture.SITTING && spot.rest() == Rest.SITS) {
            person.moveTo(spot.at().x, spot.at().y, spot.at().z, spot.yaw(), 0);
            person.setYBodyRot(spot.yaw());
            person.setYHeadRot(spot.yaw());
        }
        person.posture(spot.rest() == Rest.SITS ? Person.Posture.SITTING : Person.Posture.STANDING);
        if (person.who() != Who.FISHERWOMAN) {
            person.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (spot.rest() == Rest.SLEEPS && !person.isSleeping()) {
            BlockPos bed = BlockPos.containing(spot.at());
            if (level.getBlockState(bed).getBlock() instanceof BedBlock) {
                person.startSleeping(bed);
            }
        }
    }

    static Vec3 hop(ServerLevel level, Hollow hollow, Vec3 from, Vec3 to) {
        double here = hollow.along(from.x, from.z);
        double there = hollow.along(to.x, to.z);
        double top = hollow.length();
        boolean below = here < top - 2 && from.y < hollow.cliff().getY() - 1;
        boolean goesBelow = there < top - 2 && to.y < hollow.cliff().getY() - 1 && there < hollow.shore();
        double goal;
        if (below && there > MOUTH && there - here > HOP) {
            goal = here < MOUTH - 1.5 ? MOUTH : Math.min(here + HOP, top);
        } else if (goesBelow && here - there > HOP && here > MOUTH + 1.5) {
            goal = Math.abs(hollow.aside(from.x, from.z)) > HOP / 2.0 || here > top + 2 ? top : Math.max(here - HOP, MOUTH);
        } else {
            return to;
        }
        Vec3 line = hollow.line(goal, 0);
        BlockPos at = goal < hollow.shore() ? new BlockPos(Mth.floor(line.x), hollow.slope(goal) + 1, Mth.floor(line.z)) : ground(level, BlockPos.containing(line));
        return Vec3.atBottomCenterOf(at);
    }

    private static void catches(ServerLevel level, Coast coast, Hollow hollow, List<Person> her) {
        if (her.isEmpty() || coast.drowned() || coast.moved(Family.HERS)) {
            return;
        }
        Person woman = her.getFirst();
        Spot kitchen = kitchen(hollow);
        int now = level.getServer().getTickCount() % CATCH_TICKS;
        if (woman.position().distanceTo(kitchen.at()) > 1 || Talks.about(woman)) {
            return;
        }
        Vec3 wall = kitchen.at().add(Vec3.directionFromRotation(0, kitchen.yaw()).scale(2)).add(0, 1.2, 0);
        if (now < CHECK_TICKS) {
            reach(level, woman, wall);
        } else if (now < CATCH_TICKS / 2 && now >= CATCH_TICKS / 2 - CHECK_TICKS) {
            woman.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            woman.swing(InteractionHand.MAIN_HAND);
            level.playSound(null, woman.blockPosition(), SoundEvents.SMOKER_SMOKE, SoundSource.BLOCKS, 1, 1);
        }
    }

    static void reach(ServerLevel level, Person woman, Vec3 wall) {
        woman.swing(InteractionHand.MAIN_HAND);
        woman.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(level.getRandom().nextBoolean() ? Items.COD : Items.SALMON));
        woman.setDropChance(EquipmentSlot.MAINHAND, 0);
        level.sendParticles(ParticleTypes.SPLASH, wall.x, wall.y, wall.z, 24, 0.25, 0.3, 0.25, 0.2);
        level.playSound(null, BlockPos.containing(wall), SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.5f, 1);
    }

    static void hush(ServerLevel level, Coast coast) {
        coast.hollow().ifPresent(hollow -> all(level, hollow).forEach(Talks::stop));
    }

    static void ashore(ServerLevel level, Coast coast, Hollow hollow) {
        all(level, hollow).forEach(person -> {
            if (person.isSleeping()) {
                person.stopSleeping();
            }
            if (!coast.moved(Family.of(person.who()))) {
                settle(level, person, spot(level, coast, hollow, person.who()), false);
            }
        });
    }

    @SubscribeEvent
    static void spawns(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && event.getEntity() instanceof Enemy && event.getSpawnType() == MobSpawnType.NATURAL) {
            Coast coast = Coast.of(level.getServer());
            BlockPos at = event.getEntity().blockPosition();
            boolean calm = !coast.drowned() && coast.hollow().filter(hollow -> at.closerThan(hollow.middle(), CALM_BLOCKS)).isPresent();
            boolean home = coast.hollow().filter(hollow -> !coast.waiting().containsAll(List.of(Family.values())) && at.closerThan(hollow.cliff(), CALM_BLOCKS / 2.0)).isPresent();
            if (calm || home) {
                event.setSpawnCancelled(true);
            }
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        stuck.clear();
    }
}
