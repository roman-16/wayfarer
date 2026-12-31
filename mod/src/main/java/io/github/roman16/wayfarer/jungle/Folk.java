package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class Folk {
    private static final int GATE_ASIDE = 6;
    private static final int GREETS_BLOCKS = 7;
    private static final int LOOK_BLOCKS = 96;
    private static final Set<Who> LEAVING = EnumSet.of(Who.CAPTAIN, Who.FROG, Who.OLD_SLOTH);
    private static final int PUDDLE_ASIDE = 8;

    private Folk() {}

    record Spot(Vec3 at, float yaw) {}

    static Optional<Person> find(ServerLevel level, Grounds grounds, Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(grounds.base()).inflate(LOOK_BLOCKS), person -> person.isAlive() && person.who() == who).stream().findFirst();
    }

    private static Spot spot(ServerLevel level, Grounds grounds, Who who) {
        return switch (who) {
            case FROG -> ground(level, grounds, -Grounds.DOOR + PUDDLE_ASIDE, Grounds.EDGE + 7);
            case OLD_SLOTH -> new Spot(grounds.at(0, 2, Grounds.TOP + 1, 1), grounds.front().toYRot());
            default -> ground(level, grounds, Grounds.DOOR + GATE_ASIDE, Grounds.EDGE + 6);
        };
    }

    private static Spot ground(ServerLevel level, Grounds grounds, int along, int out) {
        BlockPos at = grounds.side(0).at(along, 0, out);
        return new Spot(Vec3.atBottomCenterOf(Land.ground(level, at.getX(), at.getZ()).above()), grounds.front().toYRot());
    }

    static void gather(ServerLevel level, Jungle jungle, Grounds grounds) {
        for (Who who : List.of(Who.FROG, Who.OLD_SLOTH, Who.ROPE_CHILD)) {
            if (find(level, grounds, who).isEmpty()) {
                Spot spot = spot(level, grounds, who);
                Works.spawn(level, Things.PERSON.get(), spot.at(), spot.yaw(), person -> person.who(who));
            }
            greets(level, grounds, who);
        }
        Captain.attend(level, jungle, grounds);
        Revels.calls(level, jungle, grounds);
    }

    private static void greets(ServerLevel level, Grounds grounds, Who who) {
        Trip trip = Trip.of(level.getServer());
        if (trip.said("jungle." + who.id())) {
            return;
        }
        find(level, grounds, who).ifPresent(person -> {
            if (level.getNearestPlayer(person, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player) && Math.abs(player.getY() - person.getY()) < 3) {
                Revels.greet(person, player);
            }
        });
    }

    static boolean parts(Person person) {
        return person.who() == Who.WATCHER || LEAVING.contains(person.who());
    }

    static void part(ServerLevel level, Jungle jungle, Grounds grounds) {
        for (Who who : LEAVING) {
            find(level, grounds, who).ifPresent(Person::discard);
        }
        if (jungle.captain() == Jungle.Captive.FREE) {
            Trip.of(level.getServer()).say("captain.freed");
        }
        jungle.captain(Jungle.Captive.GONE);
        Temple.net(grounds).stream().filter(at -> level.getBlockState(at).is(Things.SNARE.get())).forEach(at -> level.removeBlock(at, false));
        Price.carryHome(level, jungle, grounds);
    }
}
