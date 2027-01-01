package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Courtiers;
import io.github.roman16.wayfarer.coast.Moving.Lack;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Speech {
    private static final int ASKS_BLOCKS = 5;
    private static final int CLIFF_BLOCKS = 24;
    private static final int FED = 12;
    private static final int GREETS_BLOCKS = 7;
    private static final int LACK_TICKS = 600;
    private static final int PATIENCE = 20;
    private static final int SAVED = 3;
    private static final int SHOUTS_BLOCKS = 96;
    private static final int SUPPERS = 4;
    private static final int TABLE_BLOCKS = 9;

    private static Optional<Moving.Found> asked = Optional.empty();
    private static Optional<Lack> told = Optional.empty();
    private static int toldAt;
    private static int waited;

    private Speech() {}

    private static Voice voice(Who who) {
        return Voice.valueOf(who.name());
    }

    private static String key(Who who, String line) {
        return who.id() + ".wayfarer." + line;
    }

    private static Talk says(Talk talk, Who who, String line) {
        return talk.say(voice(who), key(who, line));
    }

    public static void greet(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Coast coast = Coast.of(player.server);
        if (!(person.who() == Who.CHILD && brings(player, coast)) && Courtiers.fishers(person, player) || Talks.about(person) || coast.falling() || coast.hollow().isEmpty()) {
            return;
        }
        Trip trip = Trip.of(player.server);
        Talk talk = Talk.with(person);
        Who who = person.who();
        Family family = Family.of(who);
        boolean broken = coast.home(family).filter(home -> !home.built() && !Moving.whole(level, home)).isPresent();
        if (who == Who.CHILD && brings(player, coast)) {
            bertha(level, coast, talk, player);
        } else if (broken && who != Who.CHILD) {
            says(talk, family.folk().getFirst(), "hole");
        } else if (coast.taken()) {
            after(level, coast, talk, who, player);
        } else if (coast.moved(family)) {
            says(talk, who, "moved");
            List<Answer> answers = new ArrayList<>();
            if (who == Who.MEASURER) {
                offers(answers, coast, talk);
            }
            if (!answers.isEmpty()) {
                answers.add(new Answer(key(Who.MEASURER, "ask.go"), () -> says(talk, Who.MEASURER, "sunday")));
                talk.ask(answers.toArray(Answer[]::new));
            }
        } else {
            village(level, coast, trip, talk, person, player);
        }
        Talks.start(talk);
    }

    private static void village(ServerLevel level, Coast coast, Trip trip, Talk talk, Person person, ServerPlayer player) {
        switch (person.who()) {
            case BOATBUILDER -> says(talk, Who.BOATBUILDER, "turned");
            case CHILD -> child(level, trip, talk);
            case COOK -> says(talk, Who.COOK, "fish").then(() -> feed(level, List.of(player)));
            case FISHERMAN -> {
                boolean first = !trip.said("coast");
                trip.say("coast");
                fisherman(level, coast, trip, says(talk, Who.FISHERMAN, first ? "down" : coast.shard() == Region.Shard.LEFT ? "left" : "again"));
            }
            case FISHERWOMAN -> {
                trip.say("coast.her");
                woman(level, trip, says(talk, Who.FISHERWOMAN, "lean"), person);
            }
            case MEASURER -> {
                trip.say("coast.measure");
                measurer(coast, trip, says(talk, Who.MEASURER, Moving.lacks().map(lack -> "lacks." + lack.key).orElse("measure")));
            }
            case NET_MENDER -> says(talk, Who.NET_MENDER, "nets");
            case OLDER_TWIN, YOUNGER_TWIN -> twins(talk, "older", "younger");
            default -> {}
        }
    }

    private static void twins(Talk talk, String older, String younger) {
        says(says(talk, Who.OLDER_TWIN, older), Who.YOUNGER_TWIN, younger);
    }

    private static void child(ServerLevel level, Trip trip, Talk talk) {
        trip.say("coast.child");
        if (Bertha.near(level).isEmpty()) {
            says(talk, Who.CHILD, "plate");
            return;
        }
        trip.say("coast.bertha");
        says(talk, Who.CHILD, "bertha").ask(new Answer(key(Who.CHILD, "ask.sure"), () -> says(talk, Who.CHILD, "looks")), new Answer(key(Who.CHILD, "ask.hello"), () -> says(talk, Who.CHILD, "louder")));
    }

    private static void once(List<Answer> answers, Trip trip, Who who, String asks, Runnable then) {
        if (!trip.said("coast." + who.id() + "." + asks)) {
            answers.add(new Answer(key(who, "ask." + asks), () -> {
                trip.say("coast." + who.id() + "." + asks);
                then.run();
            }));
        }
    }

    private static void fisherman(ServerLevel level, Coast coast, Trip trip, Talk talk) {
        List<Answer> answers = new ArrayList<>();
        once(answers, trip, Who.FISHERMAN, "light", () -> fisherman(level, coast, trip, says(talk, Who.FISHERMAN, "ours")));
        once(answers, trip, Who.FISHERMAN, "wall", () -> fisherman(level, coast, trip, says(talk, Who.FISHERMAN, "holds")));
        if (trip.said("coast.fisherman.light") && !coast.done()) {
            once(answers, trip, Who.FISHERMAN, "take", () -> fisherman(level, coast, trip, says(talk, Who.FISHERMAN, "up")));
        }
        if (coast.shardSeen() && !coast.done()) {
            answers.add(new Answer(key(Who.FISHERMAN, "ask.keep"), () -> says(talk, Who.FISHERMAN, "keep").then(() -> Shards.leave(level.getServer(), coast))));
        }
        if (!answers.isEmpty()) {
            answers.add(new Answer(key(Who.FISHERMAN, "ask.go"), () -> says(talk, Who.FISHERMAN, "go")));
            talk.ask(answers.toArray(Answer[]::new));
        }
    }

    private static void woman(ServerLevel level, Trip trip, Talk talk, Person woman) {
        List<Answer> answers = new ArrayList<>();
        once(answers, trip, Who.FISHERWOMAN, "reach", () -> {
            talk.then(() -> Folk.reach(level, woman, woman.position().add(0, 1.2, 0).add(woman.getLookAngle().multiply(1, 0, 1).normalize())));
            woman(level, trip, says(talk, Who.FISHERWOMAN, "reach"), woman);
        });
        once(answers, trip, Who.FISHERWOMAN, "cliff", () -> woman(level, trip, says(says(talk, Who.FISHERWOMAN, "grass"), Who.FISHERWOMAN, "grandpa"), woman));
        once(answers, trip, Who.FISHERWOMAN, "afraid", () -> woman(level, trip, says(talk, Who.FISHERWOMAN, "manners"), woman));
        if (!answers.isEmpty()) {
            answers.add(new Answer(key(Who.FISHERWOMAN, "ask.go"), () -> says(talk, Who.FISHERWOMAN, "supper")));
            talk.ask(answers.toArray(Answer[]::new));
        }
    }

    private static void measurer(Coast coast, Trip trip, Talk talk) {
        List<Answer> answers = new ArrayList<>();
        once(answers, trip, Who.MEASURER, "why", () -> measurer(coast, trip, says(says(talk, Who.MEASURER, "room"), Who.MEASURER, "year")));
        if (trip.said("coast.measurer.why")) {
            answers.add(new Answer(key(Who.MEASURER, "ask.need"), () -> says(talk, Who.MEASURER, "need")));
        }
        offers(answers, coast, talk);
        answers.add(new Answer(key(Who.MEASURER, "ask.go"), () -> says(talk, Who.MEASURER, "sunday")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static void offers(List<Answer> answers, Coast coast, Talk talk) {
        if (!coast.refused().isEmpty() && !coast.everyoneMoved()) {
            answers.add(new Answer(key(Who.MEASURER, "ask.after_all"), () -> says(talk, Who.MEASURER, "after_all").then(coast::offer)));
        }
    }

    static void feed(ServerLevel level, List<ServerPlayer> guests) {
        for (ServerPlayer guest : guests) {
            guest.getFoodData().eat(FED, 0.6f);
            level.playSound(null, guest.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.7f, 1);
        }
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        Optional.ofNullable(player.server.getPlayerList().getPlayer(player.getUUID())).ifPresent(taker -> {
            if (!taker.getInventory().add(stack)) {
                taker.drop(stack, false);
            }
            taker.level().playSound(null, taker.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1);
        });
    }

    private static void after(ServerLevel level, Coast coast, Talk talk, Who who, ServerPlayer player) {
        boolean moved = coast.moved(Family.of(who));
        switch (who) {
            case CHILD -> {
                if (coast.berthaBack()) {
                    says(talk, who, "pond");
                } else {
                    says(says(talk, who, "still"), who, "bucket");
                }
            }
            case FISHERWOMAN -> {
                if (moved && coast.fish(level.getDayTime() / Level.TICKS_PER_DAY)) {
                    says(talk, who, "saved").then(() -> give(player, new ItemStack(Items.COOKED_SALMON, SAVED)));
                } else {
                    says(talk, who, moved ? "stall" : "hook");
                }
            }
            case OLDER_TWIN, YOUNGER_TWIN -> twins(talk, "after", "after");
            default -> says(talk, who, "after");
        }
    }

    private static boolean brings(ServerPlayer player, Coast coast) {
        return coast.drowned() && !coast.berthaBack() && player.getInventory().contains(stack -> stack.is(Things.BERTHA_BUCKET.get()));
    }

    private static void bertha(ServerLevel level, Coast coast, Talk talk, ServerPlayer player) {
        says(talk, Who.CHILD, "her").then(() -> {
            ServerPlayer giver = level.getServer().getPlayerList().getPlayer(player.getUUID());
            if (giver == null || !takes(giver, coast)) {
                return;
            }
            Bertha.release(level, coast);
            says(says(talk, Who.CHILD, "fatter"), Who.FISHERWOMAN, "rod").then(() -> give(giver, new ItemStack(Things.HER_ROD.get()))).say(Voice.FISHERWOMAN, key(Who.FISHERWOMAN, "bite"));
        });
    }

    private static boolean takes(ServerPlayer giver, Coast coast) {
        for (int slot = 0; !coast.berthaBack() && slot < giver.getInventory().getContainerSize(); slot++) {
            if (giver.getInventory().getItem(slot).is(Things.BERTHA_BUCKET.get())) {
                giver.getInventory().setItem(slot, new ItemStack(Items.BUCKET));
                coast.bringBertha();
                return true;
            }
        }
        return false;
    }

    static void moments(ServerLevel level, Coast coast, Hollow hollow) {
        Trip trip = Trip.of(level.getServer());
        if (coast.falling()) {
            shout(level, coast, hollow, trip);
            return;
        }
        if (coast.drowned()) {
            ashore(level, coast, hollow, trip);
            return;
        }
        first(level, coast, hollow, trip, Who.FISHERMAN, "coast");
        first(level, coast, hollow, trip, Who.FISHERWOMAN, "coast.her");
        first(level, coast, hollow, trip, Who.CHILD, Bertha.near(level).isPresent() ? "coast.bertha" : "coast.child");
        first(level, coast, hollow, trip, Who.MEASURER, "coast.measure");
        guide(level, coast, hollow);
        asks(level, coast, hollow);
        supper(level, coast, hollow);
        for (Family family : Family.values()) {
            if (coast.moved(family) && !trip.said("coast.moved." + family)) {
                arrive(level, coast, hollow, trip, family);
                return;
            }
        }
        if (coast.everyoneMoved() && !trip.said("coast.all")) {
            Folk.find(level, hollow, Who.FISHERWOMAN).filter(woman -> level.getNearestPlayer(woman, CLIFF_BLOCKS) != null && !Talks.about(woman) && !talking(level, hollow)).ifPresent(woman -> {
                trip.say("coast.all");
                Talks.start(says(says(Talk.with(woman).reach(CLIFF_BLOCKS), Who.FISHERWOMAN, "all"), Who.FISHERWOMAN, "table"));
            });
        }
    }

    private static boolean talking(ServerLevel level, Hollow hollow) {
        return Folk.all(level, hollow).stream().anyMatch(Talks::about);
    }

    private static void first(ServerLevel level, Coast coast, Hollow hollow, Trip trip, Who who, String once) {
        if (trip.said(once) || coast.moved(Family.of(who))) {
            return;
        }
        Folk.find(level, hollow, who).filter(person -> !person.isSleeping()).ifPresent(person -> {
            Player visitor = level.getNearestPlayer(person, GREETS_BLOCKS);
            if (visitor instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player) && person.hasLineOfSight(player)) {
                greet(person, player);
            }
        });
    }

    private static void guide(ServerLevel level, Coast coast, Hollow hollow) {
        Optional<Lack> lacks = Moving.lacks();
        int now = level.getServer().getTickCount();
        if (lacks.isEmpty() || coast.taken() || lacks.equals(told) && now - toldAt < LACK_TICKS * 4 || now - toldAt < LACK_TICKS && told.isPresent()) {
            return;
        }
        Folk.find(level, hollow, Who.MEASURER).filter(old -> level.getNearestPlayer(old, CLIFF_BLOCKS) != null && !Talks.about(old) && old.getY() > Hollow.SEA).ifPresent(old -> {
            told = lacks;
            toldAt = now;
            Talks.start(says(Talk.with(old).reach(CLIFF_BLOCKS), Who.MEASURER, "lacks." + lacks.get().key));
        });
    }

    private static void asks(ServerLevel level, Coast coast, Hollow hollow) {
        if (Moving.found().isEmpty()) {
            asked = Optional.empty();
            return;
        }
        Moving.Found house = Moving.found().get();
        Folk.find(level, hollow, Who.MEASURER).ifPresent(old -> {
            boolean elsewhere = Talks.about(old) && asked.filter(house::equals).isEmpty();
            waited = elsewhere ? waited + 1 : 0;
            if (waited > PATIENCE) {
                Talks.stop(old);
            } else if (!Talks.about(old) && old.blockPosition().closerThan(house.home().step(), ASKS_BLOCKS) && level.getNearestPlayer(old, CLIFF_BLOCKS) != null) {
                asked = Optional.of(house);
                Talk talk = says(Talk.with(old).reach(CLIFF_BLOCKS), Who.MEASURER, "straight");
                Talks.start(talk.ask(new Answer(key(Who.MEASURER, "ask.ours"), () -> says(talk, Who.MEASURER, "ours").then(() -> Moving.give(level, coast, house))),
                        new Answer(key(Who.MEASURER, "ask.mine"), () -> says(talk, Who.MEASURER, "mine").then(() -> Moving.keep(coast, house)))));
            }
        });
    }

    private static void supper(ServerLevel level, Coast coast, Hollow hollow) {
        long time = Rounds.time(level);
        long day = level.getDayTime() / Level.TICKS_PER_DAY;
        BlockPos table = Harbour.shard(hollow);
        if (time < Folk.SUPPER + 600 || time > Folk.BED - 600 || coast.moved(Family.BUILDERS) || level.getPlayers(player -> player.isAlive() && player.blockPosition().closerThan(table, TABLE_BLOCKS * 2)).isEmpty()) {
            return;
        }
        Folk.find(level, hollow, Who.COOK).filter(cook -> cook.posture() == Person.Posture.SITTING && !Talks.about(cook)).ifPresent(cook -> {
            if (!coast.supper(day)) {
                return;
            }
            Talk talk = says(Talk.with(cook), Who.COOK, "sit").then(() -> feed(level, level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.blockPosition().closerThan(table, TABLE_BLOCKS))));
            List<Who> gone = Family.everyone().stream().filter(who -> coast.moved(Family.of(who))).toList();
            Who[] pair = switch ((int) (day % SUPPERS)) {
                case 0 -> new Who[] {Who.OLDER_TWIN, Who.YOUNGER_TWIN};
                case 1 -> new Who[] {Who.FISHERMAN, Who.MEASURER};
                case 2 -> new Who[] {Who.FISHERWOMAN, Who.BOATBUILDER};
                default -> new Who[] {Who.MEASURER, Who.COOK};
            };
            if (!gone.contains(pair[0]) && !gone.contains(pair[1])) {
                says(says(talk, pair[0], "supper." + day % SUPPERS), pair[1], "supper." + day % SUPPERS);
            }
            Talks.start(talk);
        });
    }

    private static void arrive(ServerLevel level, Coast coast, Hollow hollow, Trip trip, Family family) {
        BlockPos step = coast.home(family).orElseThrow().step();
        Who first = family.folk().getFirst();
        Folk.find(level, hollow, first).filter(person -> person.blockPosition().closerThan(step, GREETS_BLOCKS * 2) && level.getNearestPlayer(person, CLIFF_BLOCKS) != null && !talking(level, hollow)).ifPresent(person -> {
            trip.say("coast.moved." + family);
            Talk talk = Talk.with(person).reach(CLIFF_BLOCKS);
            if (!trip.said("coast.crooked")) {
                trip.say("coast.crooked");
                Who crooked = family == Family.HERS ? Who.MEASURER : first;
                Who dry = family == Family.HERS ? Who.FISHERWOMAN : family.folk().get(1);
                talk.say(voice(crooked), "coast.wayfarer.crooked").say(voice(dry), "coast.wayfarer.dry");
            }
            switch (family) {
                case BUILDERS -> says(says(talk, Who.BOATBUILDER, "arrives"), Who.COOK, "arrives");
                case CHILDS -> says(says(talk, Who.CHILD, "arrives"), Who.NET_MENDER, "arrives");
                case HERS -> says(says(talk, Who.FISHERWOMAN, "arrives"), Who.MEASURER, "arrives");
                case TWINS -> twins(talk, "arrives", "arrives");
            }
            Talks.start(talk);
        });
    }

    private static void shout(ServerLevel level, Coast coast, Hollow hollow, Trip trip) {
        if (trip.said("coast.shout")) {
            return;
        }
        Who who = List.of(Who.FISHERWOMAN, Who.FISHERMAN, Who.BOATBUILDER, Who.OLDER_TWIN).stream().filter(each -> !coast.moved(Family.of(each))).findFirst().orElse(Who.MEASURER);
        Folk.find(level, hollow, who).ifPresent(person -> {
            trip.say("coast.shout");
            Talks.start(says(Talk.with(person).reach(SHOUTS_BLOCKS), who, coast.everyoneMoved() ? "goes" : "run"));
        });
    }

    private static void ashore(ServerLevel level, Coast coast, Hollow hollow, Trip trip) {
        if (trip.said("coast.after") || !trip.said(Company.gift(coast)) || Talks.about(Voice.WAYFARER)) {
            return;
        }
        Folk.find(level, hollow, Who.FISHERWOMAN).filter(woman -> level.getNearestPlayer(woman, CLIFF_BLOCKS) != null && !Talks.about(woman)).ifPresent(woman -> {
            trip.say("coast.after");
            Talk talk = Talk.with(woman).reach(CLIFF_BLOCKS);
            if (coast.everyoneMoved()) {
                says(says(says(talk, Who.MEASURER, "thirty"), Who.FISHERWOMAN, "wet"), Who.CHILD, "still");
            } else {
                says(talk, Who.FISHERWOMAN, "leave").ask(new Answer("coast.wayfarer.ask.sorry", () -> says(says(talk, Who.FISHERWOMAN, "sorry"), Who.CHILD, "still")),
                        new Answer("coast.wayfarer.ask.help", () -> says(says(talk, Who.FISHERWOMAN, "hands"), Who.CHILD, "still")),
                        new Answer("coast.wayfarer.ask.quiet", () -> says(talk, Who.CHILD, "still")));
            }
            Talks.start(talk);
        });
    }

    public static boolean moment(ServerLevel level) {
        Coast coast = Coast.of(level.getServer());
        Trip trip = Trip.of(level.getServer());
        return coast.falling() || coast.drowned() && !trip.said("coast.after") && coast.hollow().filter(hollow -> level.getPlayers(player -> player.blockPosition().closerThan(hollow.cliff(), CLIFF_BLOCKS)).size() > 0).isPresent();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        asked = Optional.empty();
        told = Optional.empty();
        toldAt = 0;
        waited = 0;
    }
}
