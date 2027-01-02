package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.burned.Confession;
import io.github.roman16.wayfarer.castle.Baker;
import io.github.roman16.wayfarer.castle.Vigil;
import io.github.roman16.wayfarer.coast.Speech;
import io.github.roman16.wayfarer.desert.Singers;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.end.LastEvening;
import io.github.roman16.wayfarer.end.Visits;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.town.Forest;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

public final class Company {
    public static final String FIRST = "voice.first";
    private static final String ALONE = "voice.alone";
    public static final String CALLED = "wend.called";
    private static final String DEAD = "voice.dead";
    private static final String FIFTH = "voice.fifth";
    private static final String FOURTH = "voice.fourth";
    private static final String GREETING = "voice.fire";
    private static final int HER_BLOCKS = 32;
    private static final String LOOK = "voice.look";
    private static final String NAME = "voice.name";
    private static final String SECOND = "voice.second";
    private static final String SEEN = "voice.seen";
    private static final String SENTENCE = "voice.sentence";
    private static final String SIXTH = "voice.sixth";
    private static final String TAKE = "voice.take";
    private static final String THIRD = "voice.third";
    private static final String WAVES = "voice.waves";

    private Company() {}

    public static String gift(Region region) {
        return "voice.gift." + region.id();
    }

    static void speak(MinecraftServer server) {
        Trip trip = Trip.of(server);
        if (Talks.about(Voice.WAYFARER) || server.getPlayerCount() == 0 || Ending.of(server).mute() || LastEvening.busy()) {
            return;
        }
        List<Region> regions = Regions.all(server);
        Optional<Region> given = regions.stream().filter(region -> region.gift() && !trip.said(gift(region))).findFirst();
        boolean listening = server.getPlayerList().getPlayers().stream().anyMatch(Talks::hears);
        if (given.isPresent() && !listening) {
            Region region = given.get();
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.NARRATOR, "gift.wayfarer." + region.id()).then(() -> trip.say(gift(region))));
            return;
        }
        if (listening || Singers.moment(server) || Speech.moment(server.overworld()) || Vigil.silent(server)) {
            return;
        }
        boolean taken = regions.stream().anyMatch(Region::gift);
        if (!trip.said(FIRST) && (taken || regions.stream().anyMatch(region -> region.shard() == Region.Shard.LEFT))) {
            Talk talk = Talk.everywhere(Voice.WAYFARER, server);
            Talks.start((taken ? talk.say(Voice.WAYFARER, "voice.wayfarer.one").say(Voice.WAYFARER, "voice.wayfarer.gasp") : talk.say(Voice.WAYFARER, "voice.wayfarer.left")).then(() -> trip.say(FIRST)));
            return;
        }
        boolean counts = !Truth.of(server).known();
        if (counts && !trip.said(SIXTH) && regions.stream().filter(Region::gift).count() > 5) {
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.WAYFARER, "voice.wayfarer.six").then(() -> List.of(SECOND, THIRD, FOURTH, FIFTH, SIXTH).forEach(trip::say)));
            return;
        }
        if (counts && !trip.said(FIFTH) && regions.stream().filter(Region::gift).count() > 4) {
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.WAYFARER, "voice.wayfarer.five").then(() -> List.of(SECOND, THIRD, FOURTH, FIFTH).forEach(trip::say)));
            return;
        }
        if (counts && !trip.said(FOURTH) && regions.stream().filter(Region::gift).count() > 3) {
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.WAYFARER, "voice.wayfarer.four").then(() -> {
                trip.say(SECOND);
                trip.say(THIRD);
                trip.say(FOURTH);
            }));
            return;
        }
        if (counts && !trip.said(THIRD) && regions.stream().filter(Region::gift).count() > 2) {
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.WAYFARER, "voice.wayfarer.three").then(() -> {
                trip.say(SECOND);
                trip.say(THIRD);
            }));
            return;
        }
        if (counts && !trip.said(SECOND) && regions.stream().filter(Region::gift).count() > 1) {
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.WAYFARER, "voice.wayfarer.two").then(() -> trip.say(SECOND)));
            return;
        }
        regions.stream().filter(region -> region.shardSeen() && !region.done() && trip.said(FIRST) && !trip.said("voice.argues." + region.id())).findFirst().ifPresent(region -> {
            trip.say("voice.argues." + region.id());
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.WAYFARER, "voice.wayfarer.argues." + region.id()));
        });
    }

    static void sit(ServerPlayer player, BlockPos fire) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        Forest forest = Forest.of(player.server);
        if (Talk.fights(player) || Vigil.silent(player.server) || LastEvening.sits(player, fire)) {
            return;
        }
        if (Ending.of(player.server).over()) {
            Visits.sits(player, fire);
            return;
        }
        if (Truth.of(player.server).known()) {
            Confidences.sit(player, fire);
            return;
        }
        boolean hers = OldWoman.moment(level, forest) && forest.home().filter(home -> home.middle().closerThan(fire, HER_BLOCKS)).isPresent();
        if (Confession.owed(player.server) && !Talks.hears(player)) {
            Talks.start(Confession.slips(player.server, Talk.by(level, fire)));
            return;
        }
        if (!trip.said(FIRST) || !asksMore(player.server, trip) || hers || Talks.byAFire() || Talks.hears(player) || trip.quiet(fire, level.getGameTime())) {
            return;
        }
        Talk talk = Talk.by(level, fire);
        if (!trip.said(GREETING)) {
            trip.say(GREETING);
            talk.say(Voice.WAYFARER, "voice.wayfarer.fire");
        }
        Talks.start(ask(level, trip, fire, talk));
    }

    static Optional<Region> open(MinecraftServer server) {
        return Regions.all(server).stream().filter(region -> region.shardSeen() && !region.done()).findFirst();
    }

    private static boolean asksMore(MinecraftServer server, Trip trip) {
        boolean later = Regions.done(server) > 1 && (!trip.said(ALONE) || !trip.said(TAKE) || !trip.said(SEEN));
        return !trip.said(DEAD) || (trip.said(Nightwalk.NAMED) || trip.said(CALLED)) && !trip.said(NAME) || trip.said(Baker.CAUGHT) && !trip.said(WAVES) || !trip.said(SENTENCE) || !trip.said(LOOK) || later || open(server).isPresent();
    }

    private static Talk ask(ServerLevel level, Trip trip, BlockPos fire, Talk talk) {
        MinecraftServer server = level.getServer();
        List<Answer> answers = new ArrayList<>();
        question(answers, level, trip, fire, talk, DEAD, "voice.wayfarer.ask.dead", "voice.wayfarer.talking");
        question(answers, level, trip, fire, talk, SENTENCE, "voice.wayfarer.ask.sentence", "voice.wayfarer.collect", "voice.wayfarer.before");
        if ((trip.said(Nightwalk.NAMED) || trip.said(CALLED)) && !trip.said(NAME)) {
            answers.add(new Answer("voice.wayfarer.ask.name", () -> {
                trip.say(NAME);
                talk.say(Voice.WAYFARER, "voice.wayfarer.you_first").ask(new Answer("voice.wayfarer.ask.wend", () -> ask(level, trip, fire, talk.say(Voice.WAYFARER, "voice.wayfarer.right"))),
                        new Answer("voice.wayfarer.ask.forget", () -> ask(level, trip, fire, talk.say(Voice.WAYFARER, "voice.wayfarer.names"))));
            }));
        }
        if (trip.said(Baker.CAUGHT)) {
            question(answers, level, trip, fire, talk, WAVES, "voice.wayfarer.ask.waves", "voice.wayfarer.waves", "voice.wayfarer.waves.more");
        }
        if (Regions.done(server) > 1) {
            question(answers, level, trip, fire, talk, ALONE, "voice.wayfarer.ask.alone", "voice.wayfarer.long");
            question(answers, level, trip, fire, talk, TAKE, "voice.wayfarer.ask.take", "voice.wayfarer.nicely");
        }
        open(server).ifPresent(region -> answers.add(new Answer("voice.wayfarer.ask.leave." + region.id(), () -> talk.say(Voice.WAYFARER, "voice.wayfarer.yours").then(() -> Shards.leave(server, region)))));
        if (answers.isEmpty() || answers.size() == 1 && open(server).isPresent() && !trip.said(LOOK)) {
            return trip.said(LOOK) ? seen(level, trip, fire, talk) : look(level, trip, fire, talk);
        }
        answers.add(quiet(level, trip, fire));
        return talk.ask(answers.toArray(Answer[]::new));
    }

    private static void question(List<Answer> answers, ServerLevel level, Trip trip, BlockPos fire, Talk talk, String once, String asks, String... says) {
        if (!trip.said(once)) {
            answers.add(new Answer(asks, () -> {
                trip.say(once);
                Truth.of(level.getServer()).feels(1);
                for (String line : says) {
                    talk.say(Voice.WAYFARER, line);
                }
                ask(level, trip, fire, talk);
            }));
        }
    }

    private static Answer quiet(ServerLevel level, Trip trip, BlockPos fire) {
        return new Answer("voice.wayfarer.ask.quiet", () -> {
            Truth.of(level.getServer()).feels(-1);
            trip.quiet(fire, level.getGameTime(), Level.TICKS_PER_DAY / 2);
        });
    }

    private static Talk look(ServerLevel level, Trip trip, BlockPos fire, Talk talk) {
        return talk.say(Voice.WAYFARER, "voice.wayfarer.look").ask(
                new Answer("voice.wayfarer.ask.stars", () -> {
                    trip.say(LOOK);
                    talk.say(Voice.WAYFARER, "voice.wayfarer.good");
                }),
                new Answer("voice.wayfarer.ask.why", () -> {
                    trip.say(LOOK);
                    talk.say(Voice.WAYFARER, "voice.wayfarer.eyes");
                }), quiet(level, trip, fire));
    }

    private static Talk seen(ServerLevel level, Trip trip, BlockPos fire, Talk talk) {
        return talk.say(Voice.WAYFARER, "voice.wayfarer.town").ask(
                new Answer("voice.wayfarer.ask.empty", () -> {
                    trip.say(SEEN);
                    talk.say(Voice.WAYFARER, "voice.wayfarer.burned").say(Voice.WAYFARER, "voice.wayfarer.strange");
                }),
                new Answer("voice.wayfarer.ask.tables", () -> {
                    trip.say(SEEN);
                    talk.say(Voice.WAYFARER, "voice.wayfarer.burned").say(Voice.WAYFARER, "voice.wayfarer.strange");
                }), quiet(level, trip, fire));
    }
}
