package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class Counting {
    static final String BENCH = "count.bench";
    public static final String DONE = "count.done";
    public static final String MET = "count.met";
    static final String READ = "count.read";
    private static final String DOUBTED = "count.doubted.";
    private static final List<String> NAMES = List.of("margit", "marlies", "marta");
    private static final String RIGHT = "marlies";

    private final Person man;
    private final ServerPlayer player;
    private final Talk talk;
    private final Trip trip;

    private Counting(Person man, ServerPlayer player) {
        this.man = man;
        this.player = player;
        this.talk = Talk.with(man);
        this.trip = Trip.of(player.server);
    }

    public static void greet(Person person, ServerPlayer player) {
        if (Talks.about(person)) {
            return;
        }
        Counting counting = new Counting(person, player);
        if (person.who() == Who.NEIGHBOUR) {
            counting.neighbour();
        } else {
            counting.speaks();
        }
        Talks.start(counting.talk);
    }

    private Counting says(String line) {
        talk.say(Voice.COUNTING_MAN, "count.wayfarer." + line);
        return this;
    }

    private Answer answer(String line, Runnable then) {
        return new Answer("count.wayfarer.ask." + line, then);
    }

    private String doubted() {
        return DOUBTED + player.server.overworld().getDayTime() / Level.TICKS_PER_DAY;
    }

    private void neighbour() {
        String line = trip.said(DONE) ? "done" : trip.said("count.neighbour") ? "again" : "seven";
        trip.say("count.neighbour");
        talk.say(Voice.NEIGHBOUR, "neighbour.wayfarer." + line);
        if (line.equals("seven")) {
            talk.say(Voice.NEIGHBOUR, "neighbour.wayfarer.sister");
        }
    }

    private void speaks() {
        if (trip.said(DONE)) {
            says(player.server.overworld().getDayTime() / Level.TICKS_PER_DAY % 2 == 0 ? "twelve" : "laughs");
            return;
        }
        if (trip.said(doubted())) {
            says("tomorrow");
            return;
        }
        if (trip.said(MET)) {
            says("again");
        } else {
            trip.say(MET);
            says("eleven").says("yesterday");
        }
        asks();
    }

    private void once(List<Answer> answers, String line, Runnable then) {
        if (!trip.said("count.asked." + line)) {
            answers.add(answer(line, () -> {
                trip.say("count.asked." + line);
                then.run();
            }));
        }
    }

    private void asks() {
        List<Answer> answers = new ArrayList<>();
        once(answers, "between", () -> says("between").says("between.look").asks());
        once(answers, "who", () -> says("who").says("who.name").says("who.lists").asks());
        if (trip.said(BENCH) || trip.said(READ)) {
            answers.add(answer("name", this::names));
        }
        answers.add(answer("mistaken", () -> {
            trip.say(doubted());
            says("mistaken").says("mistaken.more");
        }));
        answers.add(answer("later", () -> says("later")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void names() {
        says("name");
        talk.ask(NAMES.stream().map(name -> answer("name." + name, () -> {
            if (name.equals(RIGHT)) {
                knows();
            } else {
                says("wrong." + name).asks();
            }
        })).toArray(Answer[]::new));
    }

    private void knows() {
        says("right").says("right.laughed").says("right.write");
        talk.then(() -> {
            if (trip.said(DONE)) {
                return;
            }
            trip.say(DONE);
            ItemStack list = new ItemStack(Things.COUNTING_LIST.get());
            if (!player.getInventory().add(list)) {
                player.drop(list, false);
            }
            man.level().playSound(null, man.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.NEUTRAL, 1, 0.9f);
        });
        says("list").says("list.count");
    }
}
