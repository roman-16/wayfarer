package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

public final class Tales {
    private static final String BROUGHT = "snow.seeker.brought";
    private static final String GREEN = "snow.seeker.green";
    private static final String MET = "snow.seeker.met";
    private static final String AFTER = "snow.seeker.after";
    private static final int FED = 6;
    private static final int HEARD_BLOCKS = 12;

    private Tales() {}

    private static Talk says(Talk talk, Who who, String line) {
        return talk.say(Voice.valueOf(who.name()), who.id() + ".wayfarer." + line);
    }

    private static Talk she(Talk talk, String line) {
        return says(talk, Who.SEEKER, line);
    }

    private static String key(Who who, String line) {
        return who.id() + ".wayfarer." + line;
    }

    private static boolean later(Snow snow, ServerLevel level) {
        return snow.told() != Snow.Told.NOTHING && level.getDayTime() / Level.TICKS_PER_DAY > snow.toldOn();
    }

    private static Optional<ServerPlayer> bearer(ServerLevel level, Person woman, int near, Predicate<ServerPlayer> carries) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.closerThan(woman, near) && carries.test(player)).stream().findFirst();
    }

    private static boolean shard(ServerLevel level, Person woman) {
        return bearer(level, woman, HEARD_BLOCKS, Thaw::carries).isPresent();
    }

    static boolean news(Snow snow, Trip trip, ServerLevel level, Person woman, int near) {
        if (Talks.about(woman) || Thaw.turning() || woman.isSleeping()) {
            return false;
        }
        boolean brings = !trip.said(BROUGHT) && bearer(level, woman, near, Thaw::carries).isPresent();
        return !trip.said(MET) || brings || snow.green() && !trip.said(GREEN) || later(snow, level) && !trip.said(AFTER);
    }

    public static void greet(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Snow snow = Snow.of(player.server);
        Trip trip = Trip.of(player.server);
        if (Talks.about(person)) {
            return;
        }
        Talk talk = Talk.with(person).reach(HEARD_BLOCKS);
        if (person.who() == Who.SEEKER) {
            seeker(level, snow, trip, talk, person);
        } else {
            other(level, snow, trip, talk, person.who(), player);
        }
        Talks.start(talk);
    }

    private static void seeker(ServerLevel level, Snow snow, Trip trip, Talk talk, Person woman) {
        boolean first = !trip.said(MET);
        trip.say(MET);
        if (shard(level, woman) && !snow.green()) {
            trip.say(BROUGHT);
            brings(level, snow, trip, she(she(talk, "that"), "smaller"), woman);
        } else if (snow.green() && !trip.said(GREEN)) {
            trip.say(GREEN);
            asks(level, snow, trip, she(she(talk, "warm"), "cherries"), woman);
        } else if (later(snow, level) && !trip.said(AFTER)) {
            trip.say(AFTER);
            asks(level, snow, trip, she(she(talk, "back"), snow.told() == Snow.Told.NOTES ? "read_again" : "wrong"), woman);
        } else if (first) {
            asks(level, snow, trip, she(she(talk, "sit"), "forget"), woman);
        } else {
            asks(level, snow, trip, she(talk, snow.green() ? "bees" : snow.shard() == Region.Shard.TAKEN ? "stopped" : "soup"), woman);
        }
    }

    private static void brings(ServerLevel level, Snow snow, Trip trip, Talk talk, Person woman) {
        talk.ask(new Answer(key(Who.SEEKER, "ask.yours"), () -> she(she(talk, "drop"), "stand_back").then(() -> bearer(level, woman, HEARD_BLOCKS, Thaw::carries).ifPresent(player -> Thaw.bring(level, snow, player)))),
                new Answer(key(Who.SEEKER, "ask.need"), () -> asks(level, snow, trip, she(she(talk, "for_what"), "practice"), woman)),
                new Answer(key(Who.SEEKER, "ask.wait"), () -> she(talk, "wait")));
    }

    private static void once(List<Answer> answers, Trip trip, String asks, Runnable then) {
        if (!trip.said("snow.seeker." + asks)) {
            answers.add(new Answer(key(Who.SEEKER, "ask." + asks), () -> {
                trip.say("snow.seeker." + asks);
                then.run();
            }));
        }
    }

    private static void asks(ServerLevel level, Snow snow, Trip trip, Talk talk, Person woman) {
        List<Answer> answers = new ArrayList<>();
        once(answers, trip, "stones", () -> asks(level, snow, trip, she(she(she(talk, "ninth"), "winter"), "goodbye"), woman));
        if (!snow.green()) {
            once(answers, trip, "here", () -> asks(level, snow, trip, she(she(talk, "garden"), "sixty"), woman));
        }
        if (!snow.done()) {
            once(answers, trip, "looked", () -> asks(level, snow, trip, she(talk, "lake"), woman));
        }
        if (Notes.any(trip) && snow.told() == Snow.Told.NOTHING && trip.said("snow.seeker.stones")) {
            answers.add(new Answer(key(Who.SEEKER, "ask.who"), () -> who(level, snow, trip, she(talk, "who"), woman)));
        }
        if (shard(level, woman) && !snow.home()) {
            answers.add(new Answer(key(Who.SEEKER, "ask.shard"), () -> brings(level, snow, trip, she(talk, "smaller"), woman)));
        }
        answers.add(new Answer(key(Who.SEEKER, "ask.go"), () -> she(talk, "go")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static void who(ServerLevel level, Snow snow, Trip trip, Talk talk, Person woman) {
        List<Answer> answers = new ArrayList<>();
        answers.add(new Answer(key(Who.SEEKER, "ask.him"), () -> {
            tells(level, snow, trip, Snow.Told.TRUTH);
            died(trip, she(talk.say(Voice.NARRATOR, key(Who.SEEKER, "silent")), "dead"));
        }));
        if (bearer(level, woman, HEARD_BLOCKS, Notes::carries).isPresent()) {
            answers.add(new Answer(key(Who.SEEKER, "ask.notes"), () -> {
                if (bearer(level, woman, HEARD_BLOCKS, Notes::carries).filter(Notes::give).isEmpty()) {
                    return;
                }
                tells(level, snow, trip, Snow.Told.NOTES);
                she(talk.say(Voice.NARRATOR, key(Who.SEEKER, "reads")), "writes");
                died(trip, she(talk, Notes.read(trip, Notes.LAST) ? "little_one" : "taught").say(Voice.SEEKER, key(Who.SEEKER, "dead")));
            }));
        }
        answers.add(new Answer(key(Who.SEEKER, "ask.never_mind"), () -> she(talk, "ask_him")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static void tells(ServerLevel level, Snow snow, Trip trip, Snow.Told how) {
        snow.tell(how, level.getDayTime());
        trip.say(Company.CALLED);
    }

    private static void died(Trip trip, Talk talk) {
        talk.ask(new Answer(key(Who.SEEKER, "ask.with_him"), () -> why(trip, she(she(talk, "somebody"), "that_is_something"))), new Answer(key(Who.SEEKER, "ask.sentence"), () -> why(trip, she(talk, "never_goodbye"))));
    }

    private static void why(Trip trip, Talk talk) {
        if (!Notes.read(trip, Notes.WHY)) {
            she(talk, "why_unknown");
            return;
        }
        she(talk, "why").ask(new Answer(key(Who.SEEKER, "ask.eight"), () -> she(talk, "hidden")), new Answer(key(Who.SEEKER, "ask.afraid"), () -> she(talk, "hidden")));
    }

    private static void other(ServerLevel level, Snow snow, Trip trip, Talk talk, Who who, ServerPlayer player) {
        String when = snow.green() ? "green" : snow.shard() == Region.Shard.TAKEN ? "taken" : trip.said("snow." + who.id()) ? "again" : "first";
        trip.say("snow." + who.id());
        says(talk, who, when);
        switch (who) {
            case SNOW_GIRL -> {
                if (when.equals("first")) {
                    talk.ask(new Answer(key(who, "ask.rain"), () -> cow(says(talk, who, "rain"))), new Answer(key(who, "ask.breakfast"), () -> cow(says(talk, who, "breakfast"))));
                }
            }
            case SOUP_WOMAN -> talk.then(() -> feed(level, player));
            case EMBROIDERER, GARDENER -> {
                if (when.equals("first")) {
                    says(talk, who, "more");
                }
            }
            default -> {}
        }
    }

    private static void cow(Talk talk) {
        says(talk, Who.SNOW_GIRL, "cow").ask(new Answer(key(Who.SNOW_GIRL, "ask.bigger"), () -> says(talk, Who.SNOW_GIRL, "knew")), new Answer(key(Who.SNOW_GIRL, "ask.smaller"), () -> says(talk, Who.SNOW_GIRL, "drew")));
    }

    private static void feed(ServerLevel level, ServerPlayer player) {
        if (player.isAlive() && player.getFoodData().needsFood()) {
            player.getFoodData().eat(FED, 0.6f);
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.7f, 1);
        }
    }
}
