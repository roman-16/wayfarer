package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Captain {
    private static final double PACE = 0.17;
    private static final int OVER = 2;
    private static final int WALL_OUT = 30;

    private static Path path;
    private static Grounds walks;
    private static double walked = -1;

    private Captain() {}

    private record Path(List<Vec3> points, double wall, double stone, double top) {
        Vec3 at(double far) {
            double left = far;
            for (int each = 1; each < points.size(); each++) {
                Vec3 from = points.get(each - 1);
                double length = from.distanceTo(points.get(each));
                if (left <= length) {
                    return from.lerp(points.get(each), left / length);
                }
                left -= length;
            }
            return points.getLast();
        }
    }

    private static Path path(Grounds grounds) {
        if (path == null || !grounds.equals(walks)) {
            walks = grounds;
            path = plan(grounds);
        }
        return path;
    }

    private static Path plan(Grounds grounds) {
        List<Vec3> points = new ArrayList<>();
        int second = 2;
        int last = Slabs.LAST;
        points.add(grounds.at(second, Grounds.LANE - 5, Grounds.landing(second) + 1, Grounds.DOOR));
        points.add(grounds.at(second, Grounds.LANE - 5, Grounds.landing(second) + 1, Grounds.LANE - 1));
        points.add(grounds.at(second, Grounds.LANE - 5, Grounds.landing(second) + Grounds.WALL + 1, WALL_OUT));
        points.add(grounds.at(second, 20, Grounds.landing(second) + Grounds.WALL + 1, WALL_OUT));
        points.add(grounds.at(second, 19, Grounds.floor(second) + Grounds.WALL + 1, WALL_OUT));
        points.add(grounds.at(second, -WALL_OUT, Grounds.floor(second) + Grounds.WALL + 1, WALL_OUT));
        double wall = length(points);
        points.add(grounds.at(last, 20, Grounds.landing(last) + Grounds.WALL + 1, WALL_OUT));
        int high = Grounds.floor(last) + Grounds.WALL + 1;
        points.add(grounds.at(last, 19, high, WALL_OUT));
        points.add(grounds.at(last, 14, high, WALL_OUT));
        points.add(grounds.at(last, 13, high + OVER, WALL_OUT));
        points.add(grounds.at(last, 2, high + OVER, WALL_OUT));
        points.add(grounds.at(last, 1, high, WALL_OUT));
        points.add(grounds.at(last, Temple.STONE_ALONG, high, WALL_OUT));
        points.add(grounds.at(last, Temple.STONE_ALONG, Grounds.floor(last) + 1, Temple.STONES[1]));
        double stone = length(points);
        points.add(grounds.at(last, Temple.STONE_ALONG, Grounds.floor(last) + 1, Grounds.DOOR + 1));
        points.add(grounds.at(last, Temple.DOOR_ALONG - 4, Grounds.floor(last) + 1, Grounds.DOOR + 1));
        points.add(grounds.at(last, Temple.DOOR_ALONG - 4, Grounds.floor(last) + 1, Grounds.FOOT + 1));
        points.add(grounds.at(last, Temple.DOOR_ALONG - 4, Grounds.TOP + 1, Grounds.TERRACE + 1));
        points.add(grounds.at(last, -4, Grounds.TOP + 1, 4));
        points.add(grounds.at(last, 0, Grounds.TOP + 1, 4));
        return new Path(List.copyOf(points), wall, stone, length(points));
    }

    private static double length(List<Vec3> points) {
        double length = 0;
        for (int each = 1; each < points.size(); each++) {
            length += points.get(each - 1).distanceTo(points.get(each));
        }
        return length;
    }

    private static double goal(Jungle jungle, Path path) {
        return jungle.doorOpen() || jungle.taken() || jungle.furthest() >= Grounds.ROOMS ? path.top() : jungle.furthest() > 2 ? path.stone() : path.wall();
    }

    static void attend(ServerLevel level, Jungle jungle, Grounds grounds) {
        Optional<Person> here = Folk.find(level, grounds, Who.CAPTAIN);
        switch (jungle.captain()) {
            case HANGS -> {
                if (here.isEmpty()) {
                    Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(Temple.cage(grounds)), grounds.side(2).right().toYRot(), person -> {
                        person.who(Who.CAPTAIN);
                        person.posture(Person.Posture.SITTING);
                        person.setNoGravity(true);
                    });
                }
            }
            case FREE -> {
                if (walked < 0) {
                    walked = goal(jungle, path(grounds));
                    Vec3 at = path(grounds).at(walked);
                    here.ifPresent(person -> person.teleportTo(at.x, at.y, at.z));
                }
                if (here.isEmpty()) {
                    Works.spawn(level, Things.PERSON.get(), path(grounds).at(walked), 0, person -> {
                        person.who(Who.CAPTAIN);
                        person.setNoGravity(true);
                    });
                }
            }
            case GONE -> here.filter(person -> !person.leaving()).ifPresent(Person::discard);
        }
    }

    static void free(ServerLevel level, Jungle jungle, Grounds grounds, Person captain) {
        jungle.captain(Jungle.Captive.FREE);
        walked = 0;
        for (BlockPos at : Temple.net(grounds)) {
            if (level.getBlockState(at).is(Things.SNARE.get())) {
                level.destroyBlock(at, false);
            }
        }
        Vec3 down = path(grounds).at(0);
        captain.posture(Person.Posture.STANDING);
        captain.teleportTo(down.x, down.y, down.z);
        level.playSound(null, captain.blockPosition(), SoundEvents.PLAYER_BIG_FALL, SoundSource.NEUTRAL, 1, 1);
        Crowd.feel(level, grounds, Crowd.Mood.LAUGHS);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Jungle jungle = Jungle.of(server);
        if (jungle.captain() != Jungle.Captive.FREE || jungle.festival().isEmpty() || walked < 0) {
            return;
        }
        ServerLevel level = server.overworld();
        Grounds grounds = jungle.festival().get();
        Path path = path(grounds);
        double goal = goal(jungle, path);
        if (walked >= goal) {
            return;
        }
        Folk.find(level, grounds, Who.CAPTAIN).ifPresent(person -> {
            if (Talks.about(person)) {
                if (level.getNearestPlayer(person, Revels.CAPTAIN_BLOCKS) == null) {
                    Talks.stop(person);
                }
                return;
            }
            double before = walked;
            walked = Math.min(goal, walked + PACE);
            Vec3 from = person.position();
            Vec3 to = path.at(walked);
            person.moveTo(to.x, to.y, to.z, to.distanceToSqr(from) > 1.0E-4 && Math.abs(to.x - from.x) + Math.abs(to.z - from.z) > 1.0E-3 ? Compasses.yaw(from, to) : person.getYRot(), 0);
            person.setYHeadRot(person.getYRot());
            person.setYBodyRot(person.getYRot());
            if (before < path.wall() / 3 && walked >= path.wall() / 3 || before < (path.wall() + path.stone()) / 2 && walked >= (path.wall() + path.stone()) / 2) {
                Crowd.feel(level, grounds, Crowd.Mood.WHISTLES);
            }
        });
    }

    static boolean walks() {
        return path != null && walked >= 0 && Stream.of(0.0, path.wall(), path.stone(), path.top()).noneMatch(stop -> Math.abs(stop - walked) < PACE);
    }

    static void forget() {
        path = null;
        walks = null;
        walked = -1;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
