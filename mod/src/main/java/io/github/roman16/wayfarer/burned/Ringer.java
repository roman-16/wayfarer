package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.burned.BurnedTown.Stands;
import io.github.roman16.wayfarer.gift.CallBells;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.properties.RotationSegment;

public final class Ringer {
    public static final String WAITED = "ringer.waited";
    private static final String ASK_IT = "ringer.ask_it";
    private static final int HEARD_BLOCKS = 16;

    private final ServerLevel level;
    private final ServerPlayer player;
    private final Talk talk;
    private final BurnedTown town;
    private final Trip trip;

    private Ringer(Person ringer, ServerPlayer player) {
        this.level = player.serverLevel();
        this.player = player;
        this.talk = Talk.with(ringer).reach(HEARD_BLOCKS);
        this.town = BurnedTown.of(player.server);
        this.trip = Trip.of(player.server);
    }

    private static String now(BurnedTown town) {
        return town.stands() == Stands.CAMP ? "ringer.camp" : town.shard() == Shard.TAKEN ? "ringer.taken" : "ringer.town";
    }

    static boolean news(BurnedTown town, ServerLevel level, Person ringer) {
        return !Talks.about(ringer) && !ringer.isSleeping() && !Trip.of(level.getServer()).said(now(town));
    }

    static void greet(Person person, ServerPlayer player) {
        Ringer ringer = new Ringer(person, player);
        ringer.speaks();
        Talks.start(ringer.talk);
    }

    private Ringer says(String line) {
        talk.say(Voice.BELL_RINGER, "ringer.wayfarer." + line);
        return this;
    }

    private Answer answer(String line, Runnable then) {
        return new Answer("ringer.wayfarer.ask." + line, then);
    }

    private void once(List<Answer> answers, String line, Runnable then) {
        if (!trip.said("ringer.asked." + line)) {
            answers.add(answer(line, () -> {
                trip.say("ringer.asked." + line);
                then.run();
            }));
        }
    }

    private void speaks() {
        String now = now(town);
        boolean first = !trip.said(now);
        trip.say(now);
        if (town.stands() == Stands.CAMP) {
            says(first ? "camp" : "camp.again");
            camp();
            return;
        }
        if (town.shard() == Shard.TAKEN) {
            if (first) {
                says("taken").says("taken.pan");
            } else {
                says(trip.said("ringer.proud") ? "proud.again" : "taken.again");
            }
        } else if (first) {
            says("town").says("town.bell");
        } else {
            says(town.soft() > 0 ? "town.soft" : "town.again");
        }
        asks();
    }

    private void camp() {
        List<Answer> answers = new ArrayList<>();
        once(answers, "loud", () -> {
            says("loud").says("loud.lips");
            camp();
        });
        once(answers, "buried", () -> {
            says("buried");
            camp();
        });
        answers.add(answer("later", () -> says("later")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void asks() {
        List<Answer> answers = new ArrayList<>();
        if (town.limit() && !town.sign()) {
            answers.add(answer("thirty", this::thirty));
        }
        if (trip.said(WAITED) && !trip.said("ringer.proud")) {
            answers.add(answer("waited", () -> {
                trip.say("ringer.proud");
                says("proud").says("proud.more").asks();
            }));
        }
        once(answers, "loud", () -> says("loud").says("loud.lips").asks());
        once(answers, "night", () -> says("night").says("night.rang").says("night.waited").believes());
        if (town.shard() != Shard.TAKEN) {
            once(answers, "arch", () -> says("arch").says("arch.stone").asks());
            if (town.risen(level.getDayTime()) && town.hangs()) {
                answers.add(answer("shard", this::shard));
            }
        }
        if (town.gift() && town.given(player.getUUID()) && !player.getInventory().contains(stack -> stack.is(Things.CALL_BELL.get()))) {
            answers.add(answer("lost", () -> {
                says("lost");
                talk.then(() -> CallBells.give(player));
            }));
        }
        answers.add(answer("later", () -> says("later")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void believes() {
        talk.ask(answer("believe", () -> says("believe").asks()), answer("why", () -> says("why").asks()));
    }

    private void shard() {
        says("shard").says("shard.fire");
        List<Answer> answers = new ArrayList<>();
        answers.add(answer("ring", () -> says("ring").says("ring.only")));
        if (town.shard() == Shard.OPEN) {
            answers.add(answer("leave", () -> says("leave").talk.then(() -> Shards.leave(player.server, town))));
        }
        answers.add(answer("think", () -> says("later")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void thirty() {
        says("thirty");
        talk.ask(answer("it", () -> says("it").says("it.ask").sign()), answer("nobody", () -> says("nobody").sign()));
    }

    private void sign() {
        talk.then(() -> {
            trip.say(ASK_IT);
            town.signs();
            town.built().ifPresent(frame -> {
                for (BlockPos foot : List.of(Rounds.ground(level, Square.board(frame)), frame.at(6, 1, 14))) {
                    Works.set(level, foot, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, RotationSegment.convertToSegment(frame.front())));
                    if (level.getBlockEntity(foot) instanceof SignBlockEntity board) {
                        SignText text = new SignText().setColor(DyeColor.RED).setHasGlowingText(true).setMessage(1, Component.translatable("sign.wayfarer.thirty")).setMessage(2, Component.translatable("sign.wayfarer.no_more"));
                        board.setText(text, true);
                        board.setText(text, false);
                        level.sendBlockUpdated(foot, board.getBlockState(), board.getBlockState(), Works.FLAGS);
                    }
                    level.playSound(null, foot, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, 0.9f);
                }
            });
        });
    }

    public static boolean asksWhetherItWaited(Trip trip) {
        return (trip.said("ringer.asked.night") || trip.said(ASK_IT)) && !trip.said(WAITED);
    }
}
