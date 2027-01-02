package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

final class Farewell {
    private static final List<String> QUESTIONS = List.of("why", "gone", "out", "people", "afraid");
    private static final String ASKED = "end.asked.";
    private static final String LINE = "end.wayfarer.";
    private static final String MEMORY = "memory.wayfarer.";
    private static final int BUILT_BLOCKS = 24;
    private static final int BUILT_LEAST = 16;

    private final BlockPos fire;
    private final ServerLevel level;
    private final MinecraftServer server;
    private final Talk talk;
    private final Trip trip;
    private final Truth truth;

    private Farewell(ServerLevel level, BlockPos fire) {
        this.fire = fire;
        this.level = level;
        this.server = level.getServer();
        this.talk = Talk.everywhere(Voice.WAYFARER, server);
        this.trip = Trip.of(server);
        this.truth = Truth.of(server);
    }

    enum Comes {
        CALLED,
        FIRST,
        SPARED
    }

    static void begins(ServerLevel level, BlockPos fire, Comes comes) {
        Farewell farewell = new Farewell(level, fire);
        Ending ending = Ending.of(level.getServer());
        switch (comes) {
            case CALLED -> farewell.says("called").asks();
            case SPARED -> farewell.says("spared").says("spared.more").chooses();
            case FIRST -> {
                if (ending.asked()) {
                    farewell.says("again").asks();
                } else {
                    farewell.meets();
                }
            }
        }
        Talks.start(farewell.talk);
    }

    private Farewell says(String line) {
        talk.say(Voice.DRAGON, LINE + line);
        return this;
    }

    private Answer answer(String line, Runnable then) {
        return new Answer(LINE + "ask." + line, then);
    }

    private void meets() {
        List<String> memories = Memories.asked(level);
        says("so").says("so.hear");
        talk.ask(answer("piece", () -> says("piece").remembers(memories)), answer("me", () -> says("me").says("me.more").remembers(memories)), answer("silence", () -> says("silence").remembers(memories)));
    }

    private void remembers(List<String> memories) {
        says("heard");
        recalls(memories);
    }

    private void recalls(List<String> memories) {
        if (memories.isEmpty()) {
            Ending.of(server).asks();
            says("turn").asks();
            return;
        }
        String memory = memories.getFirst();
        List<String> left = memories.subList(1, memories.size());
        talk.say(Voice.DRAGON, MEMORY + memory).ask(recalled(memory, "one", left), recalled(memory, "two", left), recalled(memory, "three", left));
    }

    private Answer recalled(String memory, String how, List<String> left) {
        return new Answer(MEMORY + "ask." + memory + "." + how, () -> {
            talk.say(Voice.DRAGON, MEMORY + memory + "." + how);
            recalls(left);
        });
    }

    private void asks() {
        List<Answer> answers = new ArrayList<>();
        for (String question : QUESTIONS) {
            if (!trip.said(ASKED + question)) {
                answers.add(answer(question, () -> {
                    trip.say(ASKED + question);
                    truth.feels(1);
                    says(question).says(question + ".more").asks();
                }));
            }
        }
        answers.add(answer("ready", this::chooses));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void chooses() {
        if (!truth.listens()) {
            says("never");
        }
        says("becomes");
        List<Answer> answers = new ArrayList<>();
        answers.add(answer("sword", this::draws));
        answers.add(answer("give", this::gives));
        if (truth.listens()) {
            answers.add(answer("eyes", this::looks));
        }
        answers.add(answer("later", this::waits));
        talk.choose(answers.toArray(Answer[]::new));
    }

    private void draws() {
        boolean built = Wild.made(level, fire, BUILT_BLOCKS, 4, 8).size() > BUILT_LEAST;
        says(built ? "not_here" : "not_here.fire").says("follow");
        talk.then(() -> LastEvening.leaves(() -> LastFight.begins(level, fire)));
    }

    private void gives() {
        says("give").says("give.sure");
        talk.choose(answer("give.yes", () -> {
            says("give.lay");
            talk.then(() -> GivenBack.begins(level, fire));
        }), answer("give.no", () -> says("give.back").chooses()));
    }

    private void looks() {
        says("eyes").says("eyes.both");
        talk.ask(answer("eyes.morning", () -> {
            says("eyes.morning");
            talk.then(() -> Epilogue.begins(level, Ending.Fate.EYES, fire));
        }));
    }

    private void waits() {
        says(truth.listens() ? "later" : "later.cold");
        talk.then(() -> {
            Ending.of(server).walk();
            LastEvening.leaves(() -> {});
        });
    }
}
