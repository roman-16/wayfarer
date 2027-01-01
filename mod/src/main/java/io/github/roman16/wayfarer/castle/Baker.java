package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.castle.Castle.Fate;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Baker {
    static final String FLOUR = "castle.flour";
    public static final String CAUGHT = "castle.baker.caught";
    private static final String LINE = "baker.wayfarer.";
    private static final int ROLLS = 4;
    private static final int TOWER_BLOCKS = 8;

    private final Castle castle;
    private final ServerPlayer player;
    private final Talk talk;
    private final Trip trip;

    private Baker(Person person, ServerPlayer player) {
        this.castle = Castle.of(player.server);
        this.player = player;
        this.talk = Talk.with(person);
        this.trip = Trip.of(player.server);
    }

    static void greet(Person person, ServerPlayer player) {
        Baker baker = new Baker(person, player);
        baker.speaks(person);
        Talks.start(baker.talk);
    }

    private Baker says(String line) {
        talk.say(Voice.BAKER, LINE + line);
        return this;
    }

    private Answer answer(String line, Runnable then) {
        return new Answer(LINE + "ask." + line, then);
    }

    private long day() {
        return player.server.overworld().getDayTime() / Level.TICKS_PER_DAY;
    }

    private void speaks(Person person) {
        boolean tower = castle.standing().filter(town -> person.position().closerThan(Vec3.atBottomCenterOf(Keep.show(town)), TOWER_BLOCKS)).isPresent();
        if (castle.fate() == Fate.LEAVING) {
            says("leaving").says("leaving.listened");
        } else if (castle.fate() == Fate.SPARED) {
            says("spared").says("spared.me");
        } else if (tower) {
            trip.say(CAUGHT);
            says(Vigil.flies() ? "tower" : "tower.before");
            if (Vigil.flies() && Truth.of(player.server).known()) {
                talk.say(Voice.DRAGON, "dragon.wayfarer.waves");
            }
        } else {
            counter();
        }
    }

    private void counter() {
        boolean met = trip.said("castle.baker.met");
        trip.say("castle.baker.met");
        if (trip.said(CAUGHT) && !trip.said("castle.baker.taller")) {
            trip.say("castle.baker.taller");
            says("seen").says("seen.taller");
        } else if (castle.risen(player.server.overworld().getDayTime()) && !trip.said("castle.baker.risen")) {
            trip.say("castle.baker.risen");
            says("risen").says("risen.crown");
        } else {
            says(!met ? "first" : "again." + day() % 3);
        }
        asks();
    }

    private void once(List<Answer> answers, String line, Runnable then) {
        if (!trip.said("castle.baker." + line)) {
            answers.add(answer(line, () -> {
                trip.say("castle.baker." + line);
                then.run();
            }));
        }
    }

    private void asks() {
        List<Answer> answers = new ArrayList<>();
        String today = "castle.rolls." + day() + "." + player.getUUID();
        if (!trip.said(today)) {
            answers.add(answer("bread", () -> {
                trip.say(today);
                says("bread").talk.then(this::rolls);
                asks();
            }));
        }
        if (trip.said(CAUGHT)) {
            once(answers, "why", () -> says("why").says("why.evening").asks());
            once(answers, "afraid", () -> says("afraid").says("afraid.looks").asks());
            once(answers, "tell", () -> says("tell").asks());
            if (Truth.of(player.server).known()) {
                once(answers, "guards", () -> {
                    says("guards").talk.say(Voice.DRAGON, "dragon.wayfarer.sword");
                    asks();
                });
            }
        } else {
            if (trip.said(FLOUR)) {
                answers.add(answer("flour", () -> {
                    trip.say(CAUGHT);
                    trip.say("castle.baker.taller");
                    says("flour").says("seen").says("seen.taller").asks();
                }));
            }
            once(answers, "lord", () -> says("lord").asks());
        }
        answers.add(answer("later", () -> says("later")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void rolls() {
        ItemStack bread = new ItemStack(Items.BREAD, ROLLS);
        if (!player.getInventory().add(bread)) {
            player.drop(bread, false);
        }
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 1);
    }
}
