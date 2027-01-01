package io.github.roman16.wayfarer.village;

import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.village.Village.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public final class Mayor {
    static final int STONES = 64;
    private static final String AGREEMENT = "agreement";
    private static final String OWN = "village.own";
    private static final String WARNED = "dragon.warned";
    private static final int HEARD_BLOCKS = 12;

    private final ServerLevel level;
    private final Person mayor;
    private final Talk talk;
    private final Trip trip;
    private final Village village;

    private Mayor(ServerLevel level, Person mayor) {
        this.level = level;
        this.mayor = mayor;
        this.talk = Talk.with(mayor).reach(HEARD_BLOCKS);
        this.trip = Trip.of(level.getServer());
        this.village = Village.of(level.getServer());
    }

    private static String key(Size size) {
        return size.name().toLowerCase(Locale.ROOT);
    }

    private static String still(Village village) {
        return village.treeStands() ? "tree" : key(village.size());
    }

    private static String now(Village village) {
        return village.burned() ? "village.burned" : village.content() ? village.lowers() ? "village.lowers" : "village.content." + still(village) : village.builds() ? "village.builds" : "village.met." + key(village.size());
    }

    static boolean news(Village village, ServerLevel level, Person mayor) {
        Trip trip = Trip.of(level.getServer());
        boolean says = village.burned() || village.told(level.getDayTime()) && !village.lowers() || !village.content() && !village.builds();
        return says && !Talks.about(mayor) && !mayor.isSleeping() && !trip.said(now(village));
    }

    public static void greet(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (Talks.about(person) || Village.of(player.server).standing().isEmpty() || DragonNight.comes()) {
            return;
        }
        Mayor mayor = new Mayor(level, person);
        mayor.speaks();
        Talks.start(mayor.talk);
    }

    private Talk says(String line, Object... with) {
        return talk.say(Voice.MAYOR, "mayor.wayfarer." + line, with);
    }

    private Answer answer(String line, Runnable then) {
        return new Answer("mayor.wayfarer.ask." + line, then);
    }

    private void speaks() {
        String now = now(village);
        boolean first = !trip.said(now);
        if (!village.content() || village.told(level.getDayTime())) {
            trip.say(now);
        }
        if (village.burned()) {
            if (first) {
                says("burned.counted");
                says("burned.outside");
                ruins();
            } else {
                says(level.getDayTime() / Level.TICKS_PER_DAY % 2 == 0 ? "burned.again" : "burned.stars");
            }
        } else if (village.content()) {
            says(village.lowers() ? "lowers" : !village.told(level.getDayTime()) ? "goes" : first ? "content." + still(village) : "cats." + level.getDayTime() / Level.TICKS_PER_DAY % 3);
        } else if (village.builds()) {
            says("tomorrow");
        } else if (village.helps()) {
            busy();
        } else {
            if (first) {
                says("hello." + key(village.size()));
                says("then." + key(village.size()));
            } else {
                says("again." + key(village.size()));
            }
            asks();
        }
    }

    private void ruins() {
        talk.ask(answer("burned.sorry", () -> {
            says("burned.counting");
            says("burned.rebuild");
        }), answer("burned.why", () -> {
            says("burned.night");
            says("burned.rebuild");
        }));
    }

    private void asks() {
        List<Answer> answers = new ArrayList<>();
        if (village.size() == Size.TOWER) {
            answers.add(answer("down", () -> doubts("down")));
        } else {
            String next = key(village.size().next());
            answers.add(answer(next + ".help", () -> task(next)));
            once(answers, next + ".why", () -> {
                says(next + ".why");
                asks();
            });
            answers.add(answer(next + ".no", () -> doubts(next)));
        }
        if (trip.said(AGREEMENT)) {
            once(answers, "chimneys." + key(village.size()), () -> {
                says("chimneys." + key(village.size()));
                asks();
            });
        }
        if (!village.boarDead()) {
            once(answers, "field", () -> {
                says("field");
                says("field.runs");
                asks();
            });
        }
        answers.add(answer("later", () -> says("later")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void once(List<Answer> answers, String asks, Runnable then) {
        if (!trip.said("village.asked." + asks)) {
            answers.add(answer(asks.startsWith("chimneys") ? "chimneys" : asks, () -> {
                trip.say("village.asked." + asks);
                then.run();
            }));
        }
    }

    private void doubts(String about) {
        says(about + ".doubts");
        List<Answer> answers = new ArrayList<>();
        answers.add(answer("nice", () -> sure("nice")));
        answers.add(answer("bigger", () -> sure("bigger")));
        if (trip.said(AGREEMENT)) {
            answers.add(answer("agreement", () -> sure("agreement." + key(village.size()))));
        }
        if (trip.said(WARNED)) {
            answers.add(answer("dragon", () -> sure("dragon." + (village.size() == Size.TOWER ? "tower" : "small"))));
        }
        talk.ask(answers.toArray(Answer[]::new));
    }

    private void sure(String reason) {
        says(reason);
        talk.ask(answer("stay", () -> {
            says(village.size() == Size.TOWER ? "stays.tower" : "stays");
            own();
            talk.then(() -> village.contents(level.getDayTime()));
        }), answer("build", () -> {
            says("relieved");
            asks();
        }));
    }

    private void own() {
        if (!trip.said(OWN)) {
            trip.say(OWN);
            says("own");
            says("own.chimney");
        }
    }

    private void task(String next) {
        says(next + ".task");
        talk.then(() -> {
            village.help();
            if (village.size() == Size.MARKET) {
                lend();
            }
        });
        if (village.size() == Size.SMALL && carried() > 0) {
            talk.then(this::busy);
        }
    }

    private void busy() {
        switch (village.size()) {
            case SMALL -> {
                says("wall.left", STONES - village.stones());
                List<Answer> answers = new ArrayList<>();
                if (carried() > 0) {
                    answers.add(answer("wall.give", this::takes));
                }
                answers.add(answer("wall.no", () -> doubts("wall")));
                answers.add(answer("going", () -> {}));
                talk.ask(answers.toArray(Answer[]::new));
            }
            case WALL -> {
                says("market.left");
                talk.ask(answer("going", () -> {}), answer("market.no", () -> doubts("market")));
            }
            default -> {
                says("tower.left");
                boolean lost = level.getServer().getPlayerList().getPlayers().stream().noneMatch(player -> player.getInventory().contains(Mayor::last));
                List<Answer> answers = new ArrayList<>(List.of(answer("going", () -> {})));
                if (lost) {
                    answers.add(answer("tower.lost", () -> {
                        says("tower.another");
                        talk.then(this::lend);
                    }));
                }
                answers.add(answer("tower.no", () -> doubts("tower")));
                talk.ask(answers.toArray(Answer[]::new));
            }
        }
    }

    private List<ServerPlayer> near() {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.closerThan(mayor, HEARD_BLOCKS));
    }

    private static boolean stone(ItemStack stack) {
        return stack.is(ItemTags.STONE_CRAFTING_MATERIALS) || stack.is(ItemTags.STONE_BRICKS) || stack.is(Items.STONE) || stack.is(Items.ANDESITE) || stack.is(Items.DIORITE) || stack.is(Items.GRANITE) || stack.is(Items.TUFF) || stack.is(Items.SMOOTH_STONE);
    }

    private int carried() {
        return near().stream().mapToInt(player -> player.getInventory().items.stream().filter(Mayor::stone).mapToInt(ItemStack::getCount).sum()).sum();
    }

    private void takes() {
        int wants = STONES - village.stones();
        int got = 0;
        for (ServerPlayer player : near()) {
            for (ItemStack stack : player.getInventory().items) {
                int more = stone(stack) ? Math.min(stack.getCount(), wants - got) : 0;
                stack.shrink(more);
                got += more;
            }
        }
        village.bring(got);
        level.playSound(null, mayor.blockPosition(), SoundEvents.STONE_PLACE, SoundSource.NEUTRAL, 1, 0.8f);
        if (village.stones() < STONES) {
            says("wall.more", STONES - village.stones());
            return;
        }
        says("wall.done");
        own();
        village.helped(level.getDayTime());
    }

    static boolean last(ItemStack stack) {
        return stack.is(Items.CHISELED_STONE_BRICKS) && stack.has(DataComponents.ITEM_NAME);
    }

    private void lend() {
        ItemStack stone = new ItemStack(Items.CHISELED_STONE_BRICKS);
        stone.set(DataComponents.ITEM_NAME, Component.translatable("item.wayfarer.last_stone"));
        near().stream().findFirst().ifPresent(player -> {
            if (!player.getInventory().add(stone)) {
                player.drop(stone, false);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 0.8f);
        });
    }
}
