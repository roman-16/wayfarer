package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class Supper {
    private static final String LINE = "supper.wayfarer.";
    private static final String TOLD = "castle.supper.told";
    private static final int ENOUGH = 3;
    private static final int HEARD_BLOCKS = 20;
    private static final int LIES = -2;
    private static final int ROUNDS = 5;
    private static final int PROMISE = 4;

    private final Castle castle;
    private final boolean listens;
    private final ServerPlayer player;
    private final MinecraftServer server;
    private final Talk talk;
    private final Trip trip;
    private final Truth truth;
    private int lies;
    private int trust;

    private Supper(Person lord, ServerPlayer player) {
        this.server = player.server;
        this.player = player;
        this.castle = Castle.of(server);
        this.trip = Trip.of(server);
        this.truth = Truth.of(server);
        this.listens = truth.listens();
        this.talk = Talk.with(lord).reach(HEARD_BLOCKS);
    }

    static void sits(Person lord, ServerPlayer player) {
        Supper supper = new Supper(lord, player);
        supper.begins();
        Talks.start(supper.talk);
    }

    private Supper lord(String line) {
        talk.say(Voice.LORD, LINE + line);
        return this;
    }

    private Supper dragon(String line) {
        talk.say(Voice.DRAGON, LINE + line);
        return this;
    }

    private Answer answer(String line, Runnable then) {
        return new Answer(LINE + "ask." + line, then);
    }

    private void begins() {
        if (trip.said(TOLD)) {
            lord("again");
            offers();
            return;
        }
        lord("sit").lord("watched");
        talk.ask(answer("knew", () -> lord("knew").sees()), answer("soup", () -> lord("soup").sees()));
    }

    private void sees() {
        lord("looks");
        talk.ask(answer("light", () -> lord("light").tells()), answer("crown", () -> lord("crown").tells()));
    }

    private void tells() {
        lord("deal").lord("deal.piece").lord("sleep");
        talk.then(() -> {
            trip.say(TOLD);
            castle.seeShard();
        });
        offers();
    }

    private void offers() {
        List<Answer> answers = new ArrayList<>();
        answers.add(answer("hears", () -> lord("hears").dragon("nose").greets()));
        if (castle.shard() == Shard.OPEN) {
            answers.add(answer("keep", () -> {
                lord("keep").lord("keep.thanks");
                talk.then(() -> {
                    ends();
                    Shards.leave(server, castle);
                });
                dragon(listens ? "kept" : "kept.cold");
            }));
        }
        answers.add(answer("night", this::stays));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void greets() {
        talk.ask(answer("smells", () -> lord("smells").round(1)), answer("silence", () -> lord("silence").round(1)));
    }

    private void round(int round) {
        if (round > ROUNDS) {
            decides();
            return;
        }
        String key = "round." + round + ".";
        boolean cold = round == PROMISE && !listens;
        lord(key + "lord").dragon(key + (cold ? "dragon.cold" : "dragon"));
        if (cold) {
            talk.ask(answer(key + "cold.true", () -> lord(key + "cold.true").stays()), answer(key + "cold.lie", () -> {
                trust += 2;
                lord(key + "true").dragon(key + "cold.lie").round(round + 1);
            }));
            return;
        }
        talk.ask(answer(key + "true", () -> hears(round, "true", 1)), answer(key + "dry", () -> hears(round, "dry", 1)), answer(key + "lie", () -> hears(round, "lie", LIES)));
    }

    private void hears(int round, String how, int trusts) {
        String key = "round." + round + ".";
        trust += trusts;
        truth.feels(trusts);
        lord(key + how);
        if (trusts < 0) {
            lies++;
            dragon(key + "lie.dragon");
        } else if (round == 1 && how.equals("dry")) {
            dragon("baker").lord("baker.tells");
        }
        if (lies > 1) {
            lord("found").stays();
        } else {
            round(round + 1);
        }
    }

    private void decides() {
        if (trust < ENOUGH) {
            lord("thinks").stays();
            return;
        }
        lord("off").lord("off.heavy");
        talk.ask(answer("take", () -> {
            lord("take");
            talk.then(() -> {
                ends();
                Court.hands(player);
            });
        }), answer("no", () -> {
            lord("keep.thanks");
            talk.then(() -> {
                ends();
                Shards.leave(server, castle);
            });
            dragon(listens ? "kept" : "kept.cold");
        }));
    }

    private void stays() {
        lord("stay").lord("stay.beds");
        talk.then(() -> {
            ends();
            castle.lived().ifPresent(town -> Court.beds(server.overworld(), town));
        });
    }

    private void ends() {
        castle.sups(server.overworld().getDayTime());
    }
}
