package io.github.roman16.wayfarer.people;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Rounds {
    public static final int CHECK_TICKS = 10;
    private static final double SEAT = 0.5;
    private static final double SNAP_BLOCKS = 1.6;
    private static final int STUCK_TICKS = 160;
    private static final int UNSEEN_BLOCKS = 40;
    private static final Map<UUID, Stuck> stuck = new HashMap<>();

    private Rounds() {}

    public enum Rest {
        SITS,
        SLEEPS,
        STANDS
    }

    public record Spot(Vec3 at, float yaw, Rest rest) {
        public static Spot standing(BlockPos at, Direction looks) {
            return new Spot(Vec3.atBottomCenterOf(at), looks.toYRot(), Rest.STANDS);
        }

        public static Spot around(BlockPos at, BlockPos middle, Rest rest) {
            return new Spot(Vec3.atBottomCenterOf(at), (float) Math.toDegrees(Math.atan2(at.getX() - middle.getX(), middle.getZ() - at.getZ())), rest);
        }
    }

    private record Stuck(Vec3 goal, double left, int since) {}

    public static boolean awake(ServerLevel level, BlockPos around, int chunks) {
        return level.isPositionEntityTicking(around) && ChunkPos.rangeClosed(new ChunkPos(around), chunks).allMatch(chunk -> level.areEntitiesLoaded(chunk.toLong()));
    }

    public static long time(ServerLevel level) {
        return Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
    }

    public static BlockPos ground(ServerLevel level, BlockPos near) {
        return Land.ground(level, near.getX(), near.getZ()).above();
    }

    public static Spot seat(ServerLevel level, BlockPos at, Direction looks) {
        boolean chair = level.getBlockState(at).getBlock() instanceof StairBlock;
        return new Spot(Vec3.atBottomCenterOf(at).add(0, chair ? SEAT : 0, 0), looks.toYRot(), Rest.SITS);
    }

    public static Optional<Spot> inBed(ServerLevel level, BlockPos head) {
        BlockState bed = level.getBlockState(head);
        boolean lent = level.players().stream().anyMatch(player -> player.getSleepingPos().filter(head::equals).isPresent());
        return bed.getBlock() instanceof BedBlock && !lent ? Optional.of(new Spot(Vec3.atBottomCenterOf(head).add(0, 0.5625, 0), 0, Rest.SLEEPS)) : Optional.empty();
    }

    public static boolean walk(ServerLevel level, Person person, Spot spot, UnaryOperator<Vec3> by, double pace) {
        if (Talks.about(person)) {
            person.getNavigation().stop();
            return false;
        }
        Vec3 off = person.position().subtract(spot.at());
        boolean there = off.horizontalDistance() < 0.4 && Math.abs(off.y) < 1.3;
        if (person.isSleeping()) {
            if (spot.rest() == Rest.SLEEPS && off.horizontalDistance() < SNAP_BLOCKS) {
                return false;
            }
            person.stopSleeping();
        }
        boolean close = off.horizontalDistance() < SNAP_BLOCKS && Math.abs(off.y) < 2;
        boolean unseen = level.getNearestPlayer(person, UNSEEN_BLOCKS) == null && level.getNearestPlayer(spot.at().x, spot.at().y, spot.at().z, UNSEEN_BLOCKS, false) == null;
        if (there || close || unseen) {
            settle(level, person, spot, there);
            return false;
        }
        person.posture(Person.Posture.STANDING);
        Vec3 to = by.apply(person.position());
        Stuck last = stuck.get(person.getUUID());
        int now = level.getServer().getTickCount();
        double left = person.position().distanceTo(spot.at());
        if (last == null || !last.goal().equals(spot.at()) || left < last.left() - 1) {
            stuck.put(person.getUUID(), new Stuck(spot.at(), left, now));
        } else if (now - last.since() > STUCK_TICKS) {
            stuck.remove(person.getUUID());
            person.teleportTo(to.x, to.y, to.z);
            return true;
        }
        if (person.getNavigation().isDone() || person.tickCount % (CHECK_TICKS * 4) < CHECK_TICKS) {
            person.getNavigation().moveTo(to.x, to.y, to.z, pace);
        }
        return true;
    }

    public static void settle(ServerLevel level, Person person, Spot spot, boolean there) {
        person.getNavigation().stop();
        stuck.remove(person.getUUID());
        if (!there || person.posture() != Person.Posture.SITTING && spot.rest() == Rest.SITS) {
            person.moveTo(spot.at().x, spot.at().y, spot.at().z, spot.yaw(), 0);
            person.setYBodyRot(spot.yaw());
            person.setYHeadRot(spot.yaw());
        }
        person.posture(spot.rest() == Rest.SITS ? Person.Posture.SITTING : Person.Posture.STANDING);
        if (spot.rest() == Rest.SLEEPS && !person.isSleeping()) {
            BlockPos bed = BlockPos.containing(spot.at());
            if (level.getBlockState(bed).getBlock() instanceof BedBlock) {
                person.startSleeping(bed);
            }
        }
    }

    public static void gone(Person person) {
        if (person.isSleeping()) {
            person.stopSleeping();
        }
        person.discard();
    }

    public static Person only(ServerLevel level, List<Person> known, Spot spot, Person.Who who) {
        if (known.isEmpty()) {
            return Works.spawn(level, Things.PERSON.get(), spot.at(), spot.yaw(), person -> person.who(who));
        }
        Person person = known.stream().min(Comparator.comparingDouble(each -> each.distanceToSqr(spot.at()))).orElseThrow();
        known.stream().filter(other -> other != person).forEach(Rounds::gone);
        return person;
    }

    public static void forget() {
        stuck.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
