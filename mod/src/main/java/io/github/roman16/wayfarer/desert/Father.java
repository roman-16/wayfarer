package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class Father {
    private static final int CHECK_TICKS = 20;
    private static final int LOOK_BLOCKS = 24;
    private static final int HUMS_TICKS = 260;

    private Father() {}

    private static BlockPos seat() {
        return Inside.wagon().offset(1, 2, 0);
    }

    static void attend(ServerLevel inside) {
        if (inside.getGameTime() % CHECK_TICKS != 0 || !inside.areEntitiesLoaded(ChunkPos.asLong(seat()))) {
            return;
        }
        List<Person> here = inside.getEntitiesOfClass(Person.class, new AABB(seat()).inflate(LOOK_BLOCKS), person -> person.who() == Person.Who.FATHER);
        if (here.isEmpty()) {
            Works.spawn(inside, Things.PERSON.get(), Vec3.atBottomCenterOf(seat()), Direction.WEST.toYRot(), father -> {
                father.who(Person.Who.FATHER);
                father.posture(Person.Posture.SITTING);
            });
            return;
        }
        Person father = here.getFirst();
        Desert desert = Desert.of(inside.getServer());
        Player visitor = inside.getNearestPlayer(father, Balance.get().talk().startBlocks());
        if (visitor instanceof ServerPlayer player && !player.isSpectator() && !desert.fatherKnown()) {
            Singers.greet(father, player);
        } else if (!Talks.about(father) && Song.sung() && inside.getGameTime() % HUMS_TICKS < CHECK_TICKS) {
            Song.sing(inside, father.blockPosition(), (int) (inside.getGameTime() / HUMS_TICKS), true);
        }
    }

    static void speak(ServerLevel level, Desert desert, Talk talk) {
        if (desert.bed().isPresent()) {
            talk.say(Voice.FATHER, "father.wayfarer.after");
            return;
        }
        if (!desert.fatherKnown()) {
            desert.meetFather();
            talk.say(Voice.FATHER, "father.wayfarer.still").say(Voice.FATHER, "father.wayfarer.sit");
        } else {
            talk.say(Voice.FATHER, desert.shard() == Region.Shard.LEFT ? "father.wayfarer.left" : "father.wayfarer.again");
        }
        ask(level, desert, talk);
    }

    private static void ask(ServerLevel level, Desert desert, Talk talk) {
        Trip trip = Trip.of(level.getServer());
        List<Answer> answers = new ArrayList<>();
        if (!desert.done()) {
            answers.add(new Answer("father.wayfarer.ask.in", () -> {
                trip.say("father.in");
                ask(level, desert, talk.say(Voice.FATHER, "father.wayfarer.out").say(Voice.FATHER, "father.wayfarer.rib"));
            }));
        }
        if (!trip.said("father.here")) {
            answers.add(new Answer("father.wayfarer.ask.here", () -> {
                trip.say("father.here");
                ask(level, desert, talk.say(Voice.FATHER, "father.wayfarer.sing").say(Voice.FATHER, "father.wayfarer.stuck").say(Voice.FATHER, "father.wayfarer.tried"));
            }));
        }
        if (trip.said("girl") && !trip.said("father.girl")) {
            answers.add(new Answer("father.wayfarer.ask.girl", () -> {
                trip.say("father.girl");
                ask(level, desert, talk.say(Voice.FATHER, "father.wayfarer.girl").say(Voice.FATHER, "father.wayfarer.tell"));
            }));
        }
        if (desert.shardSeen() && !desert.done()) {
            answers.add(new Answer("father.wayfarer.ask.keep", () -> talk.say(Voice.FATHER, "father.wayfarer.stay").then(() -> Shards.leave(level.getServer(), desert))));
        }
        answers.add(new Answer("father.wayfarer.ask.exit", () -> talk.say(Voice.FATHER, "father.wayfarer.exit")));
        talk.ask(answers.toArray(Answer[]::new));
    }
}
