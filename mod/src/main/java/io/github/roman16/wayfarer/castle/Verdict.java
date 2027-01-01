package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.castle.Castle.Fate;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Trip;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

final class Verdict {
    private static final String LINE = "verdict.wayfarer.";
    private static final int COLD = -1;
    private static final int KIND = 1;

    private final Castle castle;
    private final MinecraftServer server;
    private final Talk talk;
    private final Truth truth;
    private boolean asked;

    private Verdict(MinecraftServer server) {
        this.castle = Castle.of(server);
        this.server = server;
        this.talk = Talk.everywhere(Voice.WAYFARER, server);
        this.truth = Truth.of(server);
    }

    static void falls(ServerLevel level, Castle castle) {
        MinecraftServer server = level.getServer();
        if (castle.shard() != Shard.TAKEN || castle.fate() != Fate.ASKED || !Trip.of(server).said(Company.gift(castle)) || Talks.about(Voice.WAYFARER)
                || server.getPlayerList().getPlayers().isEmpty() || server.getPlayerList().getPlayers().stream().anyMatch(Talks::hears)
                || castle.unnoticed(level.getDayTime()) && castle.lived().filter(town -> !Nights.intruders(level, town).isEmpty()).isPresent()) {
            return;
        }
        Verdict verdict = new Verdict(server);
        verdict.says("last").says("bargain").says("ten").asks();
        Talks.start(verdict.talk);
    }

    private Verdict says(String line) {
        talk.say(Voice.DRAGON, LINE + line);
        return this;
    }

    private Answer answer(String line, Runnable then) {
        return new Answer(LINE + "ask." + line, then);
    }

    private void asks() {
        Answer stay = answer("stay", this::stays);
        Answer go = answer("go", () -> {
            truth.feels(COLD);
            says("go").leaves();
        });
        if (asked) {
            talk.ask(stay, go);
            return;
        }
        talk.ask(stay, answer("why", () -> {
            asked = true;
            truth.feels(KIND);
            says("why").says("why.light").asks();
        }), go);
    }

    private void stays() {
        if (truth.listens()) {
            says("stays").says("stays.deal").says("stays.baker");
            talk.then(() -> castle.fate(Fate.SPARED, server.overworld().getDayTime()));
        } else {
            says("no").says("no.why").leaves();
        }
    }

    private void leaves() {
        says("leaves").says("leaves.cart");
        talk.then(() -> castle.fate(Fate.LEAVING, server.overworld().getDayTime()));
    }
}
