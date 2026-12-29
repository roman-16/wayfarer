package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.town.Forest;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

final class Company {
    static final String FIRST = "voice.first";
    static final String GIFT = "voice.gift";
    private static final int HER_BLOCKS = 32;
    private static final String DEAD = "voice.dead";
    private static final String GREETING = "voice.fire";
    private static final String LOOK = "voice.look";
    private static final String SENTENCE = "voice.sentence";

    private Company() {}

    static void speak(MinecraftServer server) {
        Trip trip = Trip.of(server);
        Forest forest = Forest.of(server);
        boolean gift = forest.gift() && !trip.said(GIFT);
        boolean first = (forest.gift() || forest.shard() == Forest.Shard.LEFT) && !trip.said(FIRST);
        if (!gift && !first || Talks.about(Voice.WAYFARER) || server.getPlayerCount() == 0) {
            return;
        }
        Talk talk = Talk.everywhere(Voice.WAYFARER, server);
        if (gift) {
            talk.say(Voice.NARRATOR, "town.wayfarer.gift").then(() -> trip.say(GIFT));
        }
        if (first && forest.gift()) {
            talk.say(Voice.WAYFARER, "voice.wayfarer.one").say(Voice.WAYFARER, "voice.wayfarer.gasp").then(() -> trip.say(FIRST));
        } else if (first) {
            talk.say(Voice.WAYFARER, "voice.wayfarer.left").then(() -> trip.say(FIRST));
        }
        Talks.start(talk);
    }

    static void sit(ServerPlayer player, BlockPos fire) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        boolean asksMore = !trip.said(DEAD) || !trip.said(SENTENCE) || !trip.said(LOOK);
        Forest forest = Forest.of(player.server);
        boolean hers = OldWoman.moment(level, forest) && forest.home().filter(home -> home.middle().closerThan(fire, HER_BLOCKS)).isPresent();
        if (!trip.said(FIRST) || !asksMore || hers || Talks.byAFire() || Talks.hears(player) || trip.quiet(fire, level.getGameTime())) {
            return;
        }
        Talk talk = Talk.by(level, fire);
        if (!trip.said(GREETING)) {
            trip.say(GREETING);
            talk.say(Voice.WAYFARER, "voice.wayfarer.fire");
        }
        Talks.start(ask(level, trip, fire, talk));
    }

    private static Talk ask(ServerLevel level, Trip trip, BlockPos fire, Talk talk) {
        List<Answer> answers = new ArrayList<>();
        if (!trip.said(DEAD)) {
            answers.add(new Answer("voice.wayfarer.ask.dead", () -> {
                trip.say(DEAD);
                ask(level, trip, fire, talk.say(Voice.WAYFARER, "voice.wayfarer.talking"));
            }));
        }
        if (!trip.said(SENTENCE)) {
            answers.add(new Answer("voice.wayfarer.ask.sentence", () -> {
                trip.say(SENTENCE);
                ask(level, trip, fire, talk.say(Voice.WAYFARER, "voice.wayfarer.collect").say(Voice.WAYFARER, "voice.wayfarer.before"));
            }));
        }
        if (answers.isEmpty()) {
            return look(level, trip, fire, talk);
        }
        answers.add(new Answer("voice.wayfarer.ask.quiet", () -> trip.quiet(fire, level.getGameTime(), Level.TICKS_PER_DAY / 2)));
        return talk.ask(answers.toArray(Answer[]::new));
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
                }),
                new Answer("voice.wayfarer.ask.quiet", () -> trip.quiet(fire, level.getGameTime(), Level.TICKS_PER_DAY / 2)));
    }
}
