package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.SideGate;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.walk.RidersCoatItem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Revels {
    static final int CAPTAIN_BLOCKS = 14;
    static final int FALLS = 4;
    private static final int CAUGHT_TICKS = 100;
    private static final int GREETS_BLOCKS = 8;
    private static final int GROUND = 24;
    private static final int HEARD_BLOCKS = 72;
    private static final int LEVELS = 4;

    private static int caught = -CAUGHT_TICKS;

    private Revels() {}

    private static String key(Who who, String line) {
        return who.id() + ".wayfarer." + line;
    }

    static Talk says(Talk talk, Who who, String line, Object... with) {
        return talk.say(Voice.valueOf(who.name()), key(who, line), with);
    }

    static void shout(ServerLevel level, Grounds grounds, ServerPlayer player, String line) {
        Crowd.all(level, grounds).stream().min(Comparator.comparingDouble(person -> person.distanceToSqr(player))).ifPresent(person -> {
            Talks.stop(person);
            Talks.start(Talk.with(person).reach(HEARD_BLOCKS).say(Voice.WATCHER, "jungle.wayfarer." + line));
        });
    }

    public static void greet(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Jungle jungle = Jungle.of(player.server);
        Optional<Grounds> grounds = jungle.grounds();
        if (person.who() == Who.CAPTAIN && SideGate.greets(person, player) || Talks.about(person) || grounds.isEmpty()) {
            return;
        }
        Trip trip = Trip.of(player.server);
        boolean first = !trip.said("jungle." + person.who().id());
        switch (person.who()) {
            case CAPTAIN -> captain(level, jungle, grounds.get(), trip, person, player);
            case FROG -> {
                trip.say("jungle.frog");
                Talks.start(jungle.taken() ? says(Talk.with(person), Who.FROG, "lost") : first ? says(says(Talk.with(person), Who.FROG, "bet"), Who.FROG, "fall") : says(Talk.with(person), Who.FROG, jungle.furthest() < Grounds.ROOMS ? "again" : "through"));
            }
            case OLD_SLOTH -> {
                trip.say("jungle.old_sloth");
                sloth(level, jungle, grounds.get(), trip, person, player);
            }
            case ROPE_CHILD -> child(level, jungle, trip, person, player);
            case WATCHER -> Talks.start(Talk.with(person).say(Voice.WATCHER, "jungle.wayfarer.watcher." + Math.floorMod(person.getUUID().hashCode(), LEVELS)));
            default -> {}
        }
    }

    private static void child(ServerLevel level, Jungle jungle, Trip trip, Person child, ServerPlayer player) {
        boolean first = !trip.said("jungle.rope_child");
        boolean lacks = !player.getInventory().contains(stack -> stack.is(Things.ROPE_IN_HAND.get()));
        trip.say("jungle.rope_child");
        Talk talk = Talk.with(child);
        if (!jungle.festival().isPresent()) {
            says(talk, Who.ROPE_CHILD, lacks ? "another" : "year");
        } else if (first) {
            says(says(talk, Who.ROPE_CHILD, "here"), Who.ROPE_CHILD, "uncle");
        } else {
            says(talk, Who.ROPE_CHILD, lacks ? "another" : jungle.taken() ? "won" : "mouth");
        }
        if (lacks || first) {
            talk.then(() -> level.getPlayers(near -> near.isAlive() && !near.isSpectator() && near.distanceTo(child) < Balance.get().talk().reachBlocks()).forEach(Revels::rope));
        }
        Talks.start(talk);
    }

    static void rope(ServerPlayer player) {
        if (!player.getInventory().contains(stack -> stack.is(Things.ROPE_IN_HAND.get()))) {
            ItemStack rope = new ItemStack(Things.ROPE_IN_HAND.get());
            if (!player.getInventory().add(rope)) {
                player.drop(rope, false);
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1);
        }
    }

    private static void sloth(ServerLevel level, Jungle jungle, Grounds grounds, Trip trip, Person sloth, ServerPlayer player) {
        if (jungle.taken()) {
            Talks.start(says(Talk.with(sloth), Who.OLD_SLOTH, "next"));
            return;
        }
        Talk talk = Talk.with(sloth).reach(HEARD_BLOCKS);
        if (!trip.said("jungle.through")) {
            trip.say("jungle.through");
            says(talk, Who.OLD_SLOTH, trip.said("jungle.caught." + player.getUUID()) ? "wall" : "through");
        }
        Price.ask(level, jungle, grounds, sloth, says(talk, Who.OLD_SLOTH, "prize"));
        Talks.start(talk);
    }

    private static void captain(ServerLevel level, Jungle jungle, Grounds grounds, Trip trip, Person captain, ServerPlayer player) {
        trip.say("jungle.captain");
        Talk talk = Talk.with(captain).reach(CAPTAIN_BLOCKS);
        if (jungle.captain() == Jungle.Captive.HANGS) {
            hangs(level, jungle, grounds, trip, captain, player, says(talk, Who.CAPTAIN, trip.said("captain.called") ? "still" : "laugh"));
            trip.say("captain.called");
        } else if (jungle.taken()) {
            says(talk, Who.CAPTAIN, "faster");
        } else if (grounds.onTop(captain.position())) {
            says(talk, Who.CAPTAIN, "word");
        } else {
            talks(trip, says(talk, Who.CAPTAIN, trip.said("captain.met") ? "after" : "half"));
            trip.say("captain.met");
        }
        Talks.start(talk);
    }

    private static void hangs(ServerLevel level, Jungle jungle, Grounds grounds, Trip trip, Person captain, ServerPlayer player, Talk talk) {
        List<Answer> answers = new ArrayList<>();
        answers.add(new Answer(key(Who.CAPTAIN, "ask.cut"), () -> cut(level, jungle, grounds, captain, player, talk)));
        if (!trip.said("captain.how")) {
            answers.add(new Answer(key(Who.CAPTAIN, "ask.how"), () -> {
                trip.say("captain.how");
                says(says(talk, Who.CAPTAIN, "days"), Who.CAPTAIN, trip.said("cellar.freed") ? "cellar" : "cellar.closed");
                hangs(level, jungle, grounds, trip, captain, player, talk);
            }));
        }
        answers.add(new Answer(key(Who.CAPTAIN, "ask.stay"), () -> says(talk, Who.CAPTAIN, "fair")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static void talks(Trip trip, Talk talk) {
        List<Answer> answers = new ArrayList<>();
        if (!trip.said("captain.why")) {
            answers.add(new Answer(key(Who.CAPTAIN, "ask.why"), () -> {
                trip.say("captain.why");
                says(says(says(talk, Who.CAPTAIN, "count"), Who.CAPTAIN, "keeps"), Who.CAPTAIN, "nothing");
                if (trip.said(Company.FIRST)) {
                    talk.say(Voice.WAYFARER, "voice.wayfarer.praised");
                }
                talks(trip, talk);
            }));
        }
        if (!trip.said("captain.shard")) {
            answers.add(new Answer(key(Who.CAPTAIN, "ask.shard"), () -> {
                trip.say("captain.shard");
                talks(trip, says(talk, Who.CAPTAIN, "net"));
            }));
        }
        if (!answers.isEmpty()) {
            answers.add(new Answer(key(Who.CAPTAIN, "ask.go"), () -> says(talk, Who.CAPTAIN, "wall")));
            talk.ask(answers.toArray(Answer[]::new));
        }
    }

    static void calls(ServerLevel level, Jungle jungle, Grounds grounds) {
        Trip trip = Trip.of(level.getServer());
        String once = jungle.captain() == Jungle.Captive.HANGS ? "captain.called" : jungle.taken() ? "captain.faster" : "captain.waits";
        if (jungle.captain() == Jungle.Captive.GONE || trip.said(once) || jungle.taken() && Talks.about(Voice.WAYFARER)) {
            return;
        }
        Folk.find(level, grounds, Who.CAPTAIN).ifPresent(captain -> {
            if (level.getNearestPlayer(captain, GREETS_BLOCKS + (jungle.taken() ? GROUND : 0)) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player) && !Captain.walks()) {
                if (!once.equals("captain.called")) {
                    trip.say(once);
                }
                greet(captain, player);
            }
        });
    }

    static void catches(ServerLevel level, Jungle jungle, Grounds grounds, ServerPlayer player) {
        if (jungle.taken()) {
            return;
        }
        Trip trip = Trip.of(level.getServer());
        trip.say("jungle.caught." + player.getUUID());
        int now = level.getServer().getTickCount();
        if (now - caught < CAUGHT_TICKS) {
            return;
        }
        caught = now;
        Crowd.feel(level, grounds, Crowd.Mood.WHISTLES);
        shout(level, grounds, player, trip.said("jungle.whistled") ? "wall" : "caught");
        trip.say("jungle.whistled");
    }

    private static Optional<Grounds> cheated(ServerPlayer player, BlockPos at) {
        Jungle jungle = Jungle.of(player.server);
        return player.level().dimension() == Level.OVERWORLD ? jungle.festival().filter(grounds -> grounds.near(at, Grounds.EDGE + 2) && at.getY() > grounds.base().getY() - Temple.PIT && at.getY() < grounds.base().getY() + GROUND) : Optional.empty();
    }

    @SubscribeEvent
    static void digs(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !event.getState().is(Things.PETALS.get()) && !event.getState().is(Things.SNARE.get())) {
            cheated(player, event.getPos()).ifPresent(grounds -> catches(player.serverLevel(), Jungle.of(player.server), grounds, player));
        }
    }

    @SubscribeEvent
    static void builds(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cheated(player, event.getPos()).filter(grounds -> !onAStone(grounds, event.getPos())).ifPresent(grounds -> catches(player.serverLevel(), Jungle.of(player.server), grounds, player));
        }
    }

    private static Optional<Person> netted(ServerPlayer player, BlockPos at) {
        Jungle jungle = Jungle.of(player.server);
        return player.level().dimension() == Level.OVERWORLD && jungle.captain() == Jungle.Captive.HANGS ? jungle.festival().filter(grounds -> Temple.net(grounds).contains(at)).flatMap(grounds -> Folk.find(player.serverLevel(), grounds, Who.CAPTAIN)) : Optional.empty();
    }

    @SubscribeEvent
    static void reaches(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getHand() == InteractionHand.MAIN_HAND) {
            netted(player, event.getPos()).ifPresent(captain -> {
                greet(captain, player);
                event.setCanceled(true);
            });
        }
    }

    @SubscribeEvent
    static void cuts(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            netted(player, event.getPos()).ifPresent(captain -> {
                Talks.stop(captain);
                Trip.of(player.server).say("captain.called");
                Talks.start(cut(player.serverLevel(), Jungle.of(player.server), Jungle.of(player.server).grounds().orElseThrow(), captain, player, Talk.with(captain).reach(CAPTAIN_BLOCKS)));
            });
        }
    }

    private static Talk cut(ServerLevel level, Jungle jungle, Grounds grounds, Person captain, ServerPlayer player, Talk talk) {
        talk.then(() -> Captain.free(level, jungle, grounds, captain));
        says(talk, Who.CAPTAIN, "ow");
        if (RidersCoatItem.worn(player)) {
            says(talk, Who.CAPTAIN, "coat");
        }
        Trip.of(level.getServer()).say("captain.met");
        return says(says(talk, Who.CAPTAIN, "half"), Who.CAPTAIN, "top");
    }

    private static boolean onAStone(Grounds grounds, BlockPos at) {
        return Arrays.stream(Temple.STONES).anyMatch(stone -> Temple.stone(grounds, stone).above().equals(at));
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        caught = -CAUGHT_TICKS;
    }
}
