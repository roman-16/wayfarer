package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.burned.BurnedTown.Houses;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

public final class Confession {
    private static final String LINE = "truth.wayfarer.";
    private static final List<String> FIRST = List.of("burned", "dead", "want");

    private final MinecraftServer server;
    private final Talk talk;
    private final Trip trip;
    private final BurnedTown town;

    private Confession(MinecraftServer server, Talk talk) {
        this.server = server;
        this.talk = talk;
        this.trip = Trip.of(server);
        this.town = BurnedTown.of(server);
    }

    static void faceToFace(ServerLevel level) {
        Talk talk = Talk.everywhere(Voice.WAYFARER, level.getServer());
        new Confession(level.getServer(), talk).begins(true);
        Talks.start(talk);
    }

    static void fromAfar(MinecraftServer server) {
        Talks.start(slips(server, Talk.everywhere(Voice.WAYFARER, server)));
    }

    public static boolean owed(MinecraftServer server) {
        return Luring.owes(server);
    }

    public static Talk slips(MinecraftServer server, Talk talk) {
        if (BurnedTown.of(server).fallen()) {
            talk.say(Voice.WAYFARER, LINE + "fire");
        } else {
            talk.say(Voice.WAYFARER, LINE + "left").say(Voice.WAYFARER, LINE + "left.sea");
        }
        talk.say(Voice.WAYFARER, "lure.wayfarer.small");
        new Confession(server, talk).begins(false);
        return talk;
    }

    private Confession says(String line) {
        talk.say(Voice.DRAGON, LINE + line);
        return this;
    }

    private Answer answer(String line, Runnable then) {
        return new Answer(LINE + "ask." + line, then);
    }

    private void begins(boolean here) {
        talk.say(Voice.WAYFARER, LINE + "there").ask(answer("yes", () -> admits(here ? "yes" : "yes.far")), answer("you", () -> admits("you")), answer("silence", () -> admits(here ? "silence" : "silence.far")));
    }

    private void admits(String first) {
        Truth.of(server).know();
        says(first).says("me").asks();
    }

    private void asks() {
        List<Answer> answers = new ArrayList<>();
        for (String question : FIRST) {
            if (!trip.said("dragon." + question)) {
                answers.add(answer(question, () -> {
                    trip.say("dragon." + question);
                    Truth.of(server).feels(1);
                    says(question).says(question + ".more").asks();
                }));
            }
        }
        if (answers.isEmpty()) {
            builds();
            return;
        }
        answers.add(answer("enough", this::builds));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void builds() {
        says("building");
        houses(talk, town, server, () -> says("bye"));
    }

    public static void houses(Talk talk, BurnedTown town, MinecraftServer server, Runnable then) {
        long now = server.overworld().getDayTime();
        talk.say(Voice.DRAGON, LINE + "houses").ask(
                new Answer(LINE + "ask.twenty", () -> {
                    town.tell(Houses.TWENTY, now);
                    limit(talk.say(Voice.DRAGON, LINE + "twenty"), town);
                    then.run();
                }),
                new Answer(LINE + "ask.three", () -> {
                    town.tell(Houses.THREE, now);
                    Truth.of(server).feels(-1);
                    talk.say(Voice.DRAGON, LINE + "three");
                    then.run();
                }),
                new Answer(LINE + "ask.none", () -> {
                    town.tell(Houses.NONE, now);
                    Truth.of(server).feels(-1);
                    talk.say(Voice.DRAGON, LINE + "none");
                    then.run();
                }));
    }

    public static void limit(Talk talk, BurnedTown town) {
        talk.say(Voice.DRAGON, LINE + "thirty").say(Voice.DRAGON, LINE + "thirty.tell").then(town::limits);
    }
}
