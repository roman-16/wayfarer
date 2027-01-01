package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle.Fate;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Dark;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Court {
    private static final String LINE = "lord.wayfarer.";
    private static final String STEWARD = "steward.wayfarer.";
    private static final int AFTER_SUPPER = 13200;
    private static final int COURT_ENDS = 11500;
    static final int DARK_TICKS = 24;
    private static final int LATE = 16500;
    private static final int SEES_BLOCKS = 10;
    private static final int WAKES = 23000;
    private static final Map<Runnable, Integer> later = new LinkedHashMap<>();

    private Court() {}

    enum Hour {
        AFTER,
        AWAKE,
        AWAY,
        COURT,
        DAY,
        NIGHT,
        SUPPER
    }

    static Hour hour(ServerLevel level, Castle castle) {
        long now = level.getDayTime();
        long time = Rounds.time(level);
        if (castle.lived().isEmpty() || !castle.risen(now) || Courtiers.swapped(castle, now)) {
            return Hour.AWAY;
        }
        if (castle.shard() == Shard.TAKEN) {
            return castle.unnoticed(now) ? Hour.NIGHT : Hour.AFTER;
        }
        if (castle.caught(now)) {
            return Hour.AWAKE;
        }
        if (time >= LATE && time < WAKES || castle.supped(now) && time >= AFTER_SUPPER) {
            return Hour.NIGHT;
        }
        if (time >= COURT_ENDS && time < LATE) {
            return Hour.SUPPER;
        }
        return castle.morning(now) || castle.caughtEver() ? Hour.COURT : Hour.DAY;
    }

    static Optional<Person> lord(ServerLevel level, Frame town) {
        return Courtiers.all(level, town, Who.LORD).stream().findFirst();
    }

    static BlockPos stands(Frame town) {
        return town.at(0, Hill.PLAZA + 1, 14);
    }

    private static Spot spot(ServerLevel level, Frame town, Hour hour) {
        return switch (hour) {
            case COURT -> Spot.standing(stands(town), town.front());
            case SUPPER -> Rounds.seat(level, Keep.headOfTable(town), town.front());
            case AWAKE, NIGHT -> Rounds.seat(level, Keep.fireside(town), town.left());
            default -> Spot.standing(town.at(-6, Hill.PLAZA + 1, 5), town.left());
        };
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Runnable what : later.entrySet().stream().filter(waits -> waits.getValue() <= server.getTickCount()).map(Map.Entry::getKey).toList()) {
            later.remove(what);
            what.run();
        }
        Castle castle = Castle.of(server);
        Optional<Frame> lived = castle.lived();
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || lived.isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Verdict.falls(level, castle);
        if (Courtiers.asleep(level, lived.get())) {
            return;
        }
        Hour hour = hour(level, castle);
        if (castle.risen(level.getDayTime())) {
            Keep.gate(lived.get()).stream().filter(at -> level.getBlockState(at).is(Blocks.IRON_BARS)).forEach(at -> Works.set(level, at, Blocks.AIR));
        }
        attends(level, castle, lived.get(), hour);
    }

    private static void attends(ServerLevel level, Castle castle, Frame town, Hour hour) {
        List<Person> here = Courtiers.all(level, town, Who.LORD);
        if (hour == Hour.AWAY || Duelist.in(level, town).isPresent()) {
            here.forEach(Rounds::gone);
            return;
        }
        CrownFall.forgotten(level, castle, town, hour);
        Spot spot = spot(level, town, hour);
        Person lord = Rounds.only(level, here, spot, Who.LORD);
        if (castle.shard() != Shard.TAKEN && !lord.getItemBySlot(EquipmentSlot.HEAD).is(Things.CASTLE_SHARD_IN_HAND.get())) {
            lord.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Things.CASTLE_SHARD_IN_HAND.get()));
            lord.setDropChance(EquipmentSlot.HEAD, 0);
        }
        if (hour == Hour.NIGHT) {
            if (!Nights.walking()) {
                Nights.begins(town, lord);
            }
        } else {
            Rounds.walk(level, lord, spot, from -> way(town, from, spot.at()), 0.8);
            castle.crown(lord.blockPosition());
        }
        if (!castle.shardSeen() && level.getNearestPlayer(lord, SEES_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && lord.hasLineOfSight(player)) {
            castle.seeShard();
        }
    }

    private static Vec3 way(Frame town, Vec3 from, Vec3 to) {
        Vec3 gate = Vec3.atBottomCenterOf(town.at(0, Hill.PLAZA + 1, Keep.HALF));
        Vec3 off = from.subtract(Vec3.atBottomCenterOf(town.origin()));
        boolean within = off.dot(Vec3.atLowerCornerOf(town.front().getNormal())) < Keep.HALF - 1;
        boolean inside = to.subtract(Vec3.atBottomCenterOf(town.origin())).dot(Vec3.atLowerCornerOf(town.front().getNormal())) < Keep.HALF;
        return within == inside ? to : gate;
    }

    static boolean gathers(ServerLevel level, Castle castle, Frame town) {
        long time = Rounds.time(level);
        return Duelist.in(level, town).isPresent() || hour(level, castle) == Hour.COURT && (time >= WAKES || time < COURT_ENDS / 2);
    }

    static void greet(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Castle castle = Castle.of(player.server);
        Trip trip = Trip.of(player.server);
        switch (hour(level, castle)) {
            case AFTER -> Talks.start(Talk.with(person).say(Voice.LORD, LINE + (castle.fate() == Fate.SPARED ? "spared" : castle.swapped() ? "swapped" : "taken")));
            case AWAKE -> Talks.start(Talk.with(person).say(Voice.LORD, LINE + "awake").say(Voice.LORD, LINE + "awake.asks"));
            case AWAY -> {}
            case COURT -> morning(castle, person, player);
            case DAY -> {
                boolean met = trip.said("castle.lord.met");
                trip.say("castle.lord.met");
                Talks.start(met ? Talk.with(person).say(Voice.LORD, LINE + "busy") : Talk.with(person).say(Voice.LORD, LINE + "first").say(Voice.LORD, LINE + "first.supper"));
            }
            case NIGHT -> {
                if (Nights.nods() && castle.shard() != Shard.TAKEN) {
                    Nights.reach(player, person);
                }
            }
            case SUPPER -> {
                if (castle.supped(level.getDayTime())) {
                    Talks.start(Talk.with(person).say(Voice.LORD, LINE + "beds"));
                } else {
                    Supper.sits(person, player);
                }
            }
        }
    }

    private static void morning(Castle castle, Person lord, ServerPlayer player) {
        Trip trip = Trip.of(player.server);
        Talk talk = Talk.with(lord).say(Voice.LORD, LINE + (castle.caughtEver() && !trip.said("castle.asked") ? "court.caught" : "court"));
        if (castle.caughtEver()) {
            trip.say("castle.asked");
        }
        Talks.start(talk.ask(new Answer(LINE + "ask.duel", () -> talk.say(Voice.LORD, LINE + "duel").say(Voice.LORD, LINE + "duel.rules").then(() -> Duelist.stands(lord))), new Answer(LINE + "ask.slept", () -> talk.say(Voice.LORD, LINE + "slept")), new Answer(LINE + "ask.evening", () -> talk.say(Voice.LORD, LINE + "evening"))));
    }

    static void steward(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Castle castle = Castle.of(player.server);
        String line = castle.fate() == Fate.SPARED ? "spared" : !castle.risen(level.getDayTime()) ? "rests." + level.getDayTime() / Level.TICKS_PER_DAY % 2 : switch (hour(level, castle)) {
            case AFTER, AWAY -> "after";
            case AWAKE, NIGHT -> "night";
            case COURT -> "court";
            case DAY -> "risen";
            case SUPPER -> castle.supped(level.getDayTime()) ? "night" : "supper";
        };
        Talks.start(Talk.with(person).say(Voice.STEWARD, STEWARD + line));
    }

    static void hands(ServerPlayer player) {
        Castle castle = Castle.of(player.server);
        if (castle.shard() == Shard.TAKEN) {
            return;
        }
        castle.seeShard();
        Optional<Person> lord = castle.standing().flatMap(town -> lord(player.serverLevel(), town));
        Shards.gain(player.serverLevel(), lord.map(person -> person.blockPosition().above()).orElse(player.blockPosition()), player, castle, Things.CASTLE_SHARD_IN_HAND.get());
        castle.give();
        lord.filter(person -> !castle.swapped()).ifPresent(person -> person.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
    }

    static void beds(ServerLevel level, Frame town) {
        List<ServerPlayer> guests = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && Keep.inside(town, player.blockPosition()));
        bring(level, town, guests);
        later(DARK_TICKS * 3, () -> Talks.narrate(guests, "castle.wayfarer.guest"));
    }

    static void bring(ServerLevel level, Frame town, List<ServerPlayer> guests) {
        for (int each = 0; each < guests.size(); each++) {
            ServerPlayer player = guests.get(each);
            BlockPos bed = Keep.guestBed(town, each).relative(town.back(), 2);
            PacketDistributor.sendToPlayer(player, new Dark(DARK_TICKS, false));
            later(DARK_TICKS, () -> {
                player.stopRiding();
                player.teleportTo(level, bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, town.front().toYRot(), 0);
                level.playSound(null, bed, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1, 0.8f);
            });
        }
    }

    static void later(int ticks, Runnable what) {
        later.put(what, ServerLifecycleHooks.getCurrentServer().getTickCount() + ticks);
    }

    static void forget() {
        later.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
