package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.burned.BurnedTown;
import io.github.roman16.wayfarer.burned.BurnedTown.Houses;
import io.github.roman16.wayfarer.burned.Confession;
import io.github.roman16.wayfarer.burned.Ringer;
import io.github.roman16.wayfarer.castle.Baker;
import io.github.roman16.wayfarer.dragon.Bones;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.dragon.Truth.Called;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.end.LastEvening;
import io.github.roman16.wayfarer.gift.Flight;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.village.Village;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

final class Confidences {
    static final String WARNED = "dragon.warned";
    private static final String ASKED = "dragon.asked.";
    private static final String LINE = "dragon.wayfarer.";
    private static final int AT_ONCE = 5;
    private static final int EVENINGS = 4;
    private static final int FRIENDS = 8;

    private final ServerPlayer by;
    private final BlockPos fire;
    private final ServerLevel level;
    private final MinecraftServer server;
    private final Talk talk;
    private final BurnedTown town;
    private final Trip trip;
    private final Village village;
    private boolean flies;

    private Confidences(ServerLevel level, BlockPos fire, ServerPlayer by) {
        this.by = by;
        this.fire = fire;
        this.level = level;
        this.server = level.getServer();
        this.talk = Talk.by(level, fire);
        this.town = BurnedTown.of(server);
        this.trip = Trip.of(server);
        this.village = Village.of(server);
    }

    private record Question(String id, boolean fits, Runnable then) {}

    static void sit(ServerPlayer player, BlockPos fire) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        if (Talks.byAFire() || Talks.hears(player) || Talks.about(Voice.WAYFARER) || trip.quiet(fire, level.getGameTime())) {
            return;
        }
        Confidences confidences = new Confidences(level, fire, player);
        confidences.flies = Flight.waits(player) && !trip.said(Flight.REFUSED);
        confidences.speaks();
        Talks.start(confidences.talk);
    }

    private Confidences says(String line) {
        talk.say(Voice.DRAGON, LINE + line);
        return this;
    }

    private Answer answer(String line, Runnable then) {
        return new Answer(LINE + "ask." + line, then);
    }

    private void speaks() {
        boolean greeted = trip.said("dragon.fire");
        trip.say("dragon.fire");
        if (flies) {
            Flight.offers(talk, level, fire, this::rests);
        } else if (town.houses() == Houses.UNASKED) {
            says(greets(greeted));
            Confession.houses(talk, town, server, this::asks);
        } else if (town.doubts(server.overworld().getDayTime()) && !town.limit()) {
            doubts();
        } else if (questions().isEmpty()) {
            evening();
        } else {
            says(greets(greeted)).asks();
        }
    }

    private String greets(boolean greeted) {
        Truth truth = Truth.of(server);
        return !truth.listens() ? "fire.cold" : greeted && truth.regard() >= FRIENDS ? "fire.friends" : greeted ? "fire.again" : "fire";
    }

    private void doubts() {
        says(town.houses() == Houses.THREE ? "hammering.three" : "hammering.none");
        talk.ask(answer("afraid", () -> says("afraid").limits()), answer("children", () -> says("children").limits()), answer("silence", () -> says("silence").limits()));
    }

    private void limits() {
        Confession.limit(talk, town);
        town.tell(Houses.TWENTY, server.overworld().getDayTime());
        says("just_tell");
        asks();
    }

    private List<Question> questions() {
        Village.Plea plea = village.plea(trip.said("village.met.small"));
        return List.of(
                new Question("name", !Truth.of(server).called(), this::name),
                new Question("waited", Ringer.asksWhetherItWaited(trip), () -> {
                    trip.say(Ringer.WAITED);
                    says("waited").says("waited.more").asks();
                }),
                new Question("lied", true, () -> plain("lied")),
                new Question("village", plea != Village.Plea.NONE, () -> village(plea)),
                new Question("true", true, () -> plain("true")),
                new Question("burned_me", trip.dragonFlown(), () -> plain("burned_me")),
                new Question("eye", true, () -> plain("eye")),
                new Question("forest", Forest.of(server).done(), this::forest),
                new Question("nest", trip.said("nest"), () -> plain("nest")),
                new Question("fetch", true, () -> plain("fetch")),
                new Question("riders", true, () -> plain("riders")),
                new Question("agreement", trip.said("agreement"), () -> plain("agreement")),
                new Question("bones", trip.said(Bones.SEEN), () -> plain("bones")),
                new Question("knife", trip.said(Smithy.TIP), () -> plain("knife")),
                new Question("tower", trip.said(Baker.CAUGHT), () -> plain("tower")),
                new Question("hear", true, () -> plain("hear"))).stream().filter(question -> question.fits() && !trip.said(ASKED + question.id())).toList();
    }

    private void asks() {
        List<Answer> answers = new ArrayList<>();
        questions().stream().limit(AT_ONCE).forEach(question -> answers.add(answer(question.id(), () -> {
            trip.say(ASKED + question.id());
            Truth.of(server).feels(1);
            question.then().run();
        })));
        open().ifPresent(region -> answers.add(new Answer("voice.wayfarer.ask.leave." + region.id(), () -> talk.say(Voice.WAYFARER, "voice.wayfarer.yours").then(() -> Shards.leave(server, region)))));
        decides(answers);
        answers.add(answer("enough", () -> {
            says("enough");
            rests();
        }));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void decides(List<Answer> answers) {
        if (Flight.waits(by) && trip.said(Flight.REFUSED)) {
            answers.add(answer("dream", () -> Flight.offers(talk, level, fire, this::rests)));
        }
        if (Ending.of(server).fate() == Ending.Fate.WALKED && LastEvening.night(level)) {
            answers.add(answer("decide", () -> LastEvening.calls(by, fire)));
        }
    }

    private Optional<Region> open() {
        return Company.open(server);
    }

    private void rests() {
        trip.quiet(fire, level.getGameTime(), Level.TICKS_PER_DAY / 2);
    }

    private void plain(String line) {
        says(line).says(line + ".more").asks();
    }

    private void name() {
        says("name");
        talk.ask(Arrays.stream(Called.values()).map(called -> answer("call." + called.id(), () -> {
            Truth.of(server).call(called);
            Truth.of(server).feels(called == Called.NOTHING ? 0 : 1);
            says("called." + called.id()).asks();
        })).toArray(Answer[]::new));
    }

    private void forest() {
        says("forest").says("forest.more");
        talk.ask(answer("what", () -> says("what").asks()), answer("good", this::asks));
    }

    private void village(Village.Plea plea) {
        switch (plea) {
            case BURNED -> says("village.burned").says("village.burned.more").asks();
            case SMALL -> says("village").says("village.guard").smoke("village.small");
            default -> says("village").says("village.guard").smoke("village.tower");
        }
    }

    private void smoke(String then) {
        talk.ask(answer("smoke", () -> {
            says("village.smoke").says(then);
            talk.then(() -> {
                trip.say(WARNED);
                village.waits(server.overworld().getDayTime());
            });
            asks();
        }));
    }

    private void evening() {
        int which = (int) (server.overworld().getDayTime() / Level.TICKS_PER_DAY % EVENINGS);
        says("evening." + which);
        List<Answer> answers = new ArrayList<>(List.of(answer("evening." + which + ".one", () -> says("evening." + which + ".one").rests()), answer("evening." + which + ".two", () -> says("evening." + which + ".two").rests())));
        decides(answers);
        answers.add(answer("enough", this::rests));
        talk.ask(answers.toArray(Answer[]::new));
    }
}
