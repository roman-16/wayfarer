package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Nightwalk {
    static final String NAMED = "friend.named";
    private static final double PACE = 1.15;
    private static final double SEAT = 0.4;
    private static final int APART = 3;
    private static final int BEHIND_BLOCKS = 22;
    private static final int CHECK_TICKS = 10;
    private static final int DAWN = 22800;
    private static final int DUSK = 12300;
    private static final int GREETS_BLOCKS = 10;
    private static final int HEARS_BLOCKS = 12;
    private static final int LOOK_BLOCKS = 96;
    private static final int LOST_BLOCKS = 64;
    private static final int TALES = 6;
    private static final int TALE_TICKS = 500;
    private static final String LIT = "friend.lit";
    private static final String MET = "friend.met";
    private static final String TALE = "friend.tale.";

    private static int rested;
    private static UUID with;

    private Nightwalk() {}

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos fire = Land.ground(level, station.at().getX(), station.at().getZ()).above();
        Works.clear(level, fire, 5, 12);
        Works.trample(level, fire, 4);
        level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        Direction side = station.facing().getClockWise();
        BlockPos beside = fire.relative(side, 3);
        level.setBlockAndUpdate(Land.ground(level, beside.getX(), beside.getZ()).above(), Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, station.facing().getAxis()));
        for (int each = 0; each < 8; each++) {
            Vec3 at = Vec3.atCenterOf(fire).add(Vec3.directionFromRotation(0, each * 45 + 20).scale(1.8));
            BlockPos stone = Land.ground(level, (int) Math.floor(at.x), (int) Math.floor(at.z)).above();
            if (level.isEmptyBlock(stone) && each != 3) {
                level.setBlockAndUpdate(stone, Things.SMALL_STONE.get().defaultBlockState());
            }
        }
        sit(level, new Trip.Station(fire, station.facing(), true));
        return fire;
    }

    private static Vec3 seat(ServerLevel level, Trip.Station station) {
        BlockPos near = station.at().relative(station.facing(), 3);
        return Vec3.atBottomCenterOf(Land.ground(level, near.getX(), near.getZ()).above());
    }

    private static void sit(ServerLevel level, Trip.Station station) {
        Works.spawn(level, Things.PERSON.get(), seat(level, station), station.facing().getOpposite().toYRot(), person -> {
            person.who(Person.Who.OLD_FRIEND);
            person.posture(Person.Posture.SITTING);
        });
    }

    static Optional<Person> find(ServerLevel level, BlockPos around) {
        return level.getEntitiesOfClass(Person.class, new AABB(around).inflate(LOOK_BLOCKS), person -> person.isAlive() && person.who() == Person.Who.OLD_FRIEND).stream().findFirst();
    }

    private static boolean night(ServerLevel level) {
        long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
        return time >= DUSK && time < DAWN;
    }

    private static int lights(ServerLevel level) {
        return (int) Regions.all(level.getServer()).stream().filter(region -> !region.done() && region.beam().isPresent()).count();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || trip.said(NAMED)) {
            return;
        }
        ServerLevel level = server.overworld();
        trip.station(Trip.Kind.FRIEND).filter(Trip.Station::raised).ifPresent(station -> {
            ServerPlayer leader = with == null ? null : server.getPlayerList().getPlayer(with);
            BlockPos around = leader == null || leader.level() != level ? station.at() : leader.blockPosition();
            if (!level.isPositionEntityTicking(around)) {
                return;
            }
            Optional<Person> friend = find(level, around);
            if (with != null) {
                walk(level, trip, station, leader, friend);
            } else if (friend.isEmpty() && level.isPositionEntityTicking(station.at()) && level.areEntitiesLoaded(ChunkPos.asLong(station.at()))) {
                sit(level, station);
            } else {
                friend.ifPresent(person -> waits(level, trip, person));
            }
        });
    }

    private static void waits(ServerLevel level, Trip trip, Person friend) {
        boolean asks = !trip.said(MET) || night(level) && !trip.said("friend.evening");
        if (asks && level.getNearestPlayer(friend, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player)) {
            greet(friend, player);
        }
    }

    private static void walk(ServerLevel level, Trip trip, Trip.Station station, ServerPlayer leader, Optional<Person> found) {
        boolean lost = leader == null || !leader.isAlive() || leader.level() != level || found.isEmpty() || found.get().distanceTo(leader) > LOST_BLOCKS;
        if (lost) {
            with = null;
            trip.unsay("friend.evening");
            found.ifPresent(friend -> {
                Talks.stop(friend);
                friend.discard();
            });
            return;
        }
        Person friend = found.get();
        boolean talking = Talks.about(friend);
        if (!night(level) && !talking) {
            parts(level, trip, friend, leader);
            return;
        }
        follow(level, friend, leader);
        if (talking) {
            return;
        }
        rested += CHECK_TICKS;
        if (rested >= TALE_TICKS && friend.distanceTo(leader) < HEARS_BLOCKS && !Talks.hears(leader)) {
            rested = 0;
            IntStream.rangeClosed(1, TALES).filter(tale -> !trip.said(TALE + tale)).findFirst().ifPresent(tale -> tell(trip, friend, tale));
        }
    }

    private static void follow(ServerLevel level, Person friend, ServerPlayer leader) {
        friend.posture(Person.Posture.STANDING);
        double away = friend.distanceTo(leader);
        if (away < APART) {
            friend.getNavigation().stop();
            return;
        }
        if (away > BEHIND_BLOCKS && leader.onGround()) {
            Vec3 back = leader.position().subtract(leader.getLookAngle().multiply(1, 0, 1).normalize().scale(HEARS_BLOCKS / 2.0));
            Campfires.beside(level, Land.ground(level, (int) Math.floor(back.x), (int) Math.floor(back.z)).above()).ifPresent(at -> friend.teleportTo(at.x, at.y, at.z));
        }
        friend.getNavigation().moveTo(leader, away > HEARS_BLOCKS ? PACE * 1.5 : PACE);
    }

    private static Talk says(Talk talk, String line, Object... with) {
        return talk.say(Voice.OLD_FRIEND, "old_friend.wayfarer." + line, with);
    }

    private static void tell(Trip trip, Person friend, int tale) {
        trip.say(TALE + tale);
        Talk talk = Talk.with(friend).reach(HEARS_BLOCKS + 4);
        says(talk, "tale." + tale + ".0");
        switch (tale) {
            case 1 -> says(talk, "tale.1.1").say(Voice.WAYFARER, "voice.wayfarer.joke");
            case 3 -> talk.ask(new Answer("old_friend.wayfarer.ask.fire", () -> says(says(talk, "gave"), "like_him")), new Answer("old_friend.wayfarer.ask.sentence", () -> says(says(talk, "middle"), "like_him")));
            case 5 -> says(talk, "tale.5.1").say(Voice.WAYFARER, "voice.wayfarer.sleep");
            default -> says(talk, "tale." + tale + ".1");
        }
        Talks.start(talk);
    }

    private static void parts(ServerLevel level, Trip trip, Person friend, ServerPlayer leader) {
        UUID to = leader.getUUID();
        friend.getNavigation().stop();
        Talks.start(says(says(says(says(says(Talk.with(friend).reach(LOST_BLOCKS), "light"), "saw"), "wend"), "aloud"), "cloak").then(() -> {
            trip.say(NAMED);
            with = null;
            ServerPlayer keeper = level.getServer().getPlayerList().getPlayer(to);
            ItemStack cloak = new ItemStack(Things.WENDS_CLOAK.get());
            if (keeper == null || !keeper.getInventory().add(cloak)) {
                friend.spawnAtLocation(cloak);
            }
            level.playSound(null, friend.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1, 0.8f);
        }).say(Voice.OLD_FRIEND, "old_friend.wayfarer.bed").then(() -> friend.leave(friend.position().subtract(leader.position()), false)));
    }

    public static void greet(Person friend, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        if (Talks.about(friend) || friend.leaving()) {
            return;
        }
        Talk talk = Talk.with(friend);
        if (with != null) {
            says(talk, "walk");
        } else if (!night(level)) {
            says(talk, trip.said(MET) ? "wait" : "look");
            if (!trip.said(MET)) {
                says(says(talk, "too"), "wait");
            }
            trip.say(MET);
        } else {
            boolean first = !trip.said(MET);
            trip.say(MET);
            trip.say("friend.evening");
            if (first) {
                says(says(talk, "look"), "too");
            }
            if (trip.said(LIT)) {
                ask(level, trip, says(talk, "back"), player);
            } else {
                says(talk, "out").ask(new Answer("old_friend.wayfarer.ask.light", () -> {
                    trip.say(LIT);
                    talk.then(() -> kindle(level, trip));
                    ask(level, trip, says(says(talk, lights(level) == 1 ? "there.one" : "there", lights(level)), "eight"), player);
                }), new Answer("old_friend.wayfarer.ask.later", () -> says(talk, "later")));
            }
        }
        Talks.start(talk);
    }

    private static void kindle(ServerLevel level, Trip trip) {
        trip.station(Trip.Kind.FRIEND).map(Trip.Station::at).filter(fire -> level.getBlockState(fire).is(Blocks.CAMPFIRE)).ifPresent(fire -> {
            level.setBlockAndUpdate(fire, level.getBlockState(fire).setValue(CampfireBlock.LIT, true));
            level.playSound(null, fire, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, 1);
        });
    }

    private static void ask(ServerLevel level, Trip trip, Talk talk, ServerPlayer player) {
        says(talk, "come").ask(new Answer("old_friend.wayfarer.ask.come", () -> {
            with = player.getUUID();
            rested = TALE_TICKS / 2;
            says(talk, "slow");
        }), new Answer("old_friend.wayfarer.ask.later", () -> says(talk, "later")));
    }

    static void forget() {
        rested = 0;
        with = null;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
