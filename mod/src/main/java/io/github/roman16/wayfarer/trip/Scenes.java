package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Scenes {
    private static final String THEIR_HORSE = "wayfarer.their_horse";
    private static final double BOLT_PACE = 1.8;
    private static final int BEHIND_BLOCKS = 2;
    private static final int CALL_BLOCKS = 28;
    private static final int CALL_UP_BLOCKS = 16;
    private static final int CHASE_BLOCKS = 80;
    private static final int CHECK_TICKS = 10;
    private static final int DAWN_TICKS = 23500;
    private static final int FIGHT_BLOCKS = 48;
    private static final int HELD_UP_TICKS = 600;
    private static final int LOOK_BLOCKS = 128;
    private static final int RIDERS_APART = 3;
    private static final int STOP_BLOCKS = 7;
    private static final Set<String> asked = new HashSet<>();
    private static int coming;
    private static boolean strangerSpoke;

    private Scenes() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (!trip.begun()) {
            return;
        }
        ServerLevel level = server.overworld();
        if (server.getTickCount() % CHECK_TICKS == 0) {
            stranger(level, trip);
            trip.station(Trip.Kind.TOWER).filter(station -> level.isLoaded(station.at())).ifPresent(station -> bolt(level, station.at()));
        }
        trip.station(Trip.Kind.TOWER).filter(Trip.Station::raised).filter(station -> level.isLoaded(station.at())).ifPresent(station -> hunt(level, trip, station));
    }

    public static void greet(Person person, ServerPlayer player) {
        if (Talks.about(person) || !(person.level() instanceof ServerLevel level)) {
            return;
        }
        switch (person.who()) {
            case STRANGER -> speak(person);
            case DESERTER -> {
                Trip.Hunt hunt = Trip.of(level.getServer()).hunt();
                if (hunt == Trip.Hunt.WAITING || hunt == Trip.Hunt.COMING || hunt == Trip.Hunt.ASKING || hunt == Trip.Hunt.LEAVING) {
                    Talks.start(new Talk(person).say(Voice.DESERTER, "deserter.wayfarer.quiet"));
                }
            }
        }
    }

    private static void stranger(ServerLevel level, Trip trip) {
        if (!level.isLoaded(trip.stranger())) {
            return;
        }
        List<Person> found = level.getEntitiesOfClass(Person.class, new AABB(trip.stranger()).inflate(LOOK_BLOCKS / 4.0), person -> person.who() == Person.Who.STRANGER);
        if (found.isEmpty() || found.getFirst().leaving()) {
            return;
        }
        Person stranger = found.getFirst();
        if (level.getDayTime() >= DAWN_TICKS) {
            stranger.leave(Vec3.atCenterOf(trip.stranger()).subtract(Vec3.atCenterOf(trip.mine())), false);
            return;
        }
        double near = Balance.get().talk().startBlocks();
        Player visitor = level.getNearestPlayer(stranger, near);
        if (!strangerSpoke && visitor != null && !visitor.isSpectator() && stranger.hasLineOfSight(visitor)) {
            speak(stranger);
        }
    }

    private static void speak(Person stranger) {
        Talk talk = new Talk(stranger);
        if (!strangerSpoke) {
            talk.say(Voice.STRANGER, "stranger.wayfarer.sit");
        }
        strangerSpoke = true;
        Talks.start(ask(talk.say(Voice.STRANGER, "stranger.wayfarer.bridge")));
    }

    private static Talk ask(Talk talk) {
        List<Answer> answers = new ArrayList<>();
        if (!asked.contains("who")) {
            answers.add(new Answer("stranger.wayfarer.ask.who", () -> {
                asked.add("who");
                ask(talk.say(Voice.STRANGER, "stranger.wayfarer.who").say(Voice.STRANGER, "stranger.wayfarer.waits"));
            }));
        }
        if (!asked.contains("way")) {
            answers.add(new Answer("stranger.wayfarer.ask.way", () -> {
                asked.add("way");
                ask(talk.say(Voice.STRANGER, "stranger.wayfarer.way").say(Voice.STRANGER, "stranger.wayfarer.blade"));
            }));
        }
        answers.add(new Answer("stranger.wayfarer.ask.night", () -> talk.say(Voice.STRANGER, "stranger.wayfarer.fire").say(Voice.STRANGER, "stranger.wayfarer.animals")));
        return talk.ask(answers.toArray(Answer[]::new));
    }

    private static List<Rider> riders(ServerLevel level, Trip trip) {
        return trip.riders().stream().map(level::getEntity).filter(Rider.class::isInstance).map(Rider.class::cast).filter(Rider::isAlive).toList();
    }

    public static void riderGone(ServerLevel level, Rider rider) {
        Trip.of(level.getServer()).riderGone(rider.getUUID());
    }

    public static void manGone(ServerLevel level) {
        Trip.of(level.getServer()).man(false);
    }

    private static Optional<ServerPlayer> nearest(ServerLevel level, Vec3 at, double reach) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(at, reach)).stream()
                .min(Comparator.comparingDouble(player -> player.distanceToSqr(at)));
    }

    private static void hunt(ServerLevel level, Trip trip, Trip.Station station) {
        Vec3 tower = Vec3.atCenterOf(station.at());
        Optional<Person> man = Tower.deserter(level, station.at());
        List<Rider> riders = riders(level, trip);
        Rider captain = captain(riders);
        boolean allGone = trip.riders().isEmpty();
        switch (trip.hunt()) {
            case WAITING -> {
                if (!trip.man()) {
                    trip.hunt(Trip.Hunt.OVER);
                } else if (man.isPresent() && nearest(level, tower, CALL_BLOCKS).isPresent()) {
                    trip.hunt(Trip.Hunt.COMING);
                    Talks.start(new Talk(man.get()).reach(FIGHT_BLOCKS).say(Voice.DESERTER, "deserter.wayfarer.gone").then(() -> come(level, trip, station))
                            .say(Voice.DESERTER, "deserter.wayfarer.please"));
                }
            }
            case COMING -> {
                if (!allGone) {
                    if (captain != null) {
                        nearest(level, tower, FIGHT_BLOCKS).ifPresent(player -> approach(level, trip, riders, player, man));
                    }
                } else if (man.isEmpty() || !Talks.about(man.get())) {
                    come(level, trip, station);
                }
            }
            case ASKING -> {
                riders.forEach(Rider::halt);
                if (allGone) {
                    trip.hunt(Trip.Hunt.SAVED);
                } else if (captain != null && !Talks.about(captain) && nearest(level, captain.position(), Balance.get().talk().reachBlocks()).isPresent()) {
                    question(level, trip, station, captain);
                }
            }
            case BETRAYED -> {
                boolean angry = riders.stream().anyMatch(Rider::angry);
                if (allGone) {
                    trip.hunt(Trip.Hunt.OVER);
                } else if (angry) {
                    fight(level, trip, riders, tower, Trip.Hunt.OVER);
                } else if (captain != null && !Talks.about(captain) && nearest(level, captain.position(), FIGHT_BLOCKS).isPresent()) {
                    pay(level, captain);
                    man.ifPresent(person -> Tower.horse(level, station.at()).ifPresent(horse -> Tower.mount(horse, person)));
                    trip.hunt(Trip.Hunt.OVER);
                }
            }
            case FIGHTING -> fight(level, trip, riders, tower, Trip.Hunt.SAVED);
            case LEAVING -> {
                if (allGone || !riders.isEmpty() && riders.stream().noneMatch(rider -> rider.position().closerThan(tower, FIGHT_BLOCKS))) {
                    trip.hunt(Trip.Hunt.SAVED);
                }
            }
            case SAVED -> {
                if (!trip.man()) {
                    trip.hunt(Trip.Hunt.OVER);
                } else if (man.isPresent()) {
                    thank(level, trip, station, man.get());
                }
            }
            case OVER -> {
                Vec3 away = away(trip, station);
                riders.stream().filter(rider -> !rider.leaving() && (rider.getTarget() == null || !rider.getTarget().isAlive())).forEach(rider -> rider.leave(away));
                man.filter(person -> !person.leaving() && !Talks.about(person)).ifPresent(person -> person.leave(away, false));
            }
        }
    }

    private static Vec3 away(Trip trip, Trip.Station station) {
        return Vec3.atCenterOf(station.at()).subtract(Vec3.atCenterOf(trip.mine())).multiply(1, 0, 1).normalize();
    }

    private static void fight(ServerLevel level, Trip trip, List<Rider> riders, Vec3 tower, Trip.Hunt won) {
        if (trip.riders().isEmpty()) {
            trip.hunt(won);
            return;
        }
        for (Rider rider : riders) {
            boolean lost = rider.getTarget() == null || !rider.getTarget().isAlive() || !rider.getTarget().position().closerThan(tower, CHASE_BLOCKS);
            if (lost) {
                nearest(level, tower, FIGHT_BLOCKS).filter(player -> !player.isCreative()).ifPresentOrElse(rider::fight, () -> {
                    if (rider.position().closerThan(tower, CALL_BLOCKS)) {
                        rider.setTarget(null);
                        rider.halt();
                    } else {
                        rider.goBack(tower);
                    }
                });
            }
        }
    }

    private static void bolt(ServerLevel level, BlockPos tower) {
        for (Horse horse : level.getEntitiesOfClass(Horse.class, new AABB(tower).inflate(LOOK_BLOCKS), horse -> horse.getTags().contains(THEIR_HORSE) && !horse.isVehicle())) {
            Player near = level.getNearestPlayer(horse, FIGHT_BLOCKS);
            if (near == null) {
                horse.discard();
            } else if (horse.getNavigation().isDone()) {
                Vec3 to = horse.position().add(horse.position().subtract(near.position()).multiply(1, 0, 1).normalize().scale(CALL_BLOCKS / 2.0));
                horse.getNavigation().moveTo(to.x, to.y, to.z, BOLT_PACE);
            }
        }
    }

    private static Rider captain(List<Rider> riders) {
        return riders.stream().min(Comparator.comparingInt(Rider::look)).orElse(null);
    }

    private static void come(ServerLevel level, Trip trip, Trip.Station station) {
        Vec3 tower = Vec3.atCenterOf(station.at());
        Optional<ServerPlayer> near = nearest(level, tower, CALL_BLOCKS);
        if (near.isEmpty() || !trip.riders().isEmpty()) {
            return;
        }
        ServerPlayer player = near.get();
        Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 behind = look.lengthSqr() < 0.5 ? tower.subtract(player.position()).multiply(1, 0, 1).normalize() : look.scale(-1);
        Balance.Riders balance = Balance.get().riders();
        Vec3 side = new Vec3(-behind.z, 0, behind.x);
        for (int each = 0; each < balance.count(); each++) {
            Vec3 at = player.position().add(behind.scale(balance.fromBlocks())).add(side.scale((each - (balance.count() - 1) / 2.0) * RIDERS_APART));
            BlockPos feet = Land.ground(level, (int) at.x, (int) at.z).above();
            int kind = each % Rider.LOOKS;
            float yaw = Compasses.yaw(at, player.position());
            Rider rider = Works.spawn(level, Things.RIDER.get(), Vec3.atBottomCenterOf(feet), yaw, made -> made.arm(kind));
            var horse = Works.spawn(level, EntityType.HORSE, Vec3.atBottomCenterOf(feet), yaw, made -> {
                made.setTamed(true);
                made.equipSaddle(new ItemStack(Items.SADDLE), SoundSource.NEUTRAL);
                made.setPersistenceRequired();
                made.addTag(THEIR_HORSE);
            });
            rider.startRiding(horse, true);
            trip.riderComes(rider.getUUID());
        }
        coming = 0;
        Vec3 horn = player.position().add(behind.scale(CALL_BLOCKS));
        level.playSound(null, horn.x, horn.y, horn.z, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 48, 1);
    }

    private static boolean reaches(Rider rider, ServerPlayer player, int blocks) {
        Vec3 off = player.position().subtract(rider.position());
        return off.horizontalDistance() <= blocks && Math.abs(off.y) <= CALL_UP_BLOCKS;
    }

    private static void approach(ServerLevel level, Trip trip, List<Rider> riders, ServerPlayer player, Optional<Person> man) {
        Rider captain = captain(riders);
        for (Rider rider : riders) {
            if (reaches(rider, player, STOP_BLOCKS + (rider == captain ? 0 : BEHIND_BLOCKS))) {
                rider.halt();
            } else {
                rider.ride(player.position());
            }
        }
        if (!reaches(captain, player, STOP_BLOCKS)) {
            if (++coming % HELD_UP_TICKS == 0) {
                Vec3 back = player.getLookAngle().multiply(-1, 0, -1).normalize();
                for (Rider rider : riders) {
                    Vec3 at = player.position().add(back.scale(CALL_BLOCKS / 2.0)).add(new Vec3(-back.z, 0, back.x).scale((rider.look() - 1) * RIDERS_APART));
                    BlockPos ground = Land.ground(level, (int) at.x, (int) at.z).above();
                    Campfires.beside(level, ground).ifPresent(spot -> rider.getRootVehicle().teleportTo(spot.x, spot.y, spot.z));
                }
            }
        } else if (man.isEmpty() || !Talks.about(man.get())) {
            trip.hunt(Trip.Hunt.ASKING);
        }
    }

    private static void question(ServerLevel level, Trip trip, Trip.Station station, Rider captain) {
        Vec3 away = away(trip, station);
        Talk talk = new Talk(captain);
        talk.say(Voice.RIDER, "rider.wayfarer.you").say(Voice.RIDER, "rider.wayfarer.seen").ask(
                new Answer("rider.wayfarer.ask.no", () -> talk.say(Voice.RIDER, "rider.wayfarer.worth", Balance.get().riders().emeralds())
                        .say(Voice.RIDER, "rider.wayfarer.open").then(() -> {
                            trip.hunt(Trip.Hunt.LEAVING);
                            riders(level, trip).forEach(rider -> rider.leave(away));
                        })),
                new Answer("rider.wayfarer.ask.tower", () -> talk.say(Voice.RIDER, "rider.wayfarer.down").then(() -> {
                    trip.hunt(Trip.Hunt.BETRAYED);
                    betray(level, station, captain);
                }).say(Voice.DESERTER, "deserter.wayfarer.betrayed").say(Voice.RIDER, "rider.wayfarer.trouble")),
                new Answer("rider.wayfarer.ask.fight", () -> talk.say(Voice.RIDER, "rider.wayfarer.pity").then(() -> nearest(level, captain.position(), FIGHT_BLOCKS)
                        .ifPresent(player -> attacked(level, player)))));
        Talks.start(talk);
    }

    private static void betray(ServerLevel level, Trip.Station station, Rider captain) {
        Tower.deserter(level, station.at()).ifPresent(person -> {
            person.low(false);
            Campfires.beside(level, captain.blockPosition()).ifPresent(at -> person.teleportTo(at.x, at.y, at.z));
        });
    }

    private static Optional<Vec3> foot(ServerLevel level, Trip.Station station) {
        BlockPos door = station.at().relative(station.facing().getOpposite(), 7);
        return Campfires.beside(level, Land.ground(level, door.getX(), door.getZ()).above());
    }

    private static void pay(ServerLevel level, Rider captain) {
        nearest(level, captain.position(), Balance.get().talk().reachBlocks()).ifPresent(player -> {
            ItemStack emeralds = new ItemStack(Items.EMERALD, Balance.get().riders().emeralds());
            if (!player.getInventory().add(emeralds)) {
                player.drop(emeralds, false);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1);
        });
    }

    public static void attacked(ServerLevel level, Player by) {
        Trip trip = Trip.of(level.getServer());
        List<Rider> riders = riders(level, trip);
        riders.forEach(Talks::stop);
        if (trip.hunt() != Trip.Hunt.BETRAYED && trip.hunt() != Trip.Hunt.OVER && trip.hunt() != Trip.Hunt.FIGHTING) {
            trip.hunt(Trip.Hunt.FIGHTING);
            level.playSound(null, by.blockPosition(), SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 1, 0.8f);
        }
        riders.stream().filter(rider -> !by.isCreative() && (!rider.angry() || rider.getTarget() == null)).forEach(rider -> rider.fight(by));
    }

    private static void thank(ServerLevel level, Trip trip, Trip.Station station, Person person) {
        if (Talks.about(person) || nearest(level, Vec3.atCenterOf(station.at()), CALL_BLOCKS).isEmpty()) {
            return;
        }
        if (person.low()) {
            person.low(false);
            foot(level, station).ifPresent(at -> person.teleportTo(at.x, at.y, at.z));
        }
        Vec3 away = away(trip, station);
        Talk talk = new Talk(person).say(Voice.DESERTER, "deserter.wayfarer.thanks").say(Voice.DESERTER, "deserter.wayfarer.rode").say(Voice.DESERTER, "deserter.wayfarer.eye");
        if (Tower.horse(level, station.at()).isPresent()) {
            talk.say(Voice.DESERTER, "deserter.wayfarer.horse");
        }
        Talks.start(talk.then(() -> {
            nearest(level, person.position(), Balance.get().talk().reachBlocks())
                    .ifPresent(player -> Tower.horse(level, station.at()).ifPresent(horse -> Tower.hand(horse, player)));
            trip.hunt(Trip.Hunt.OVER);
        }).say(Voice.DESERTER, "deserter.wayfarer.roads").then(() -> person.leave(away, false)));
    }

    @SubscribeEvent
    static void takeHorse(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof Horse horse && (horse.getTags().contains(THEIR_HORSE) || horse.getTags().contains(Tower.HIS_HORSE))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        asked.clear();
        coming = 0;
        strangerSpoke = false;
    }
}
