package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Evenings {
    static final int DAWN_TICKS = 23500;
    static final int MAN_DEGREES = 70;
    private static final int STRANGER_DEGREES = -110;
    private static final double SEAT_BLOCKS = 2.4;
    private static final double WALK_PACE = 1.1;
    private static final int ALONE_BLOCKS = 48;
    private static final int ARRIVED_BLOCKS = 4;
    private static final int CHECK_TICKS = 10;
    private static final int COMES_BLOCKS = 28;
    private static final int COMES_TICKS = 120;
    private static final int DIG_BLOWS = 6;
    private static final int DIG_TICKS = 16;
    private static final int LAST_WORDS_TICKS = 100;
    private static final int LATE_TICKS = 600;
    private static final int LOOK_BLOCKS = 32;
    private static int blows;
    private static int dead;
    private static boolean greeted;
    private static boolean offered;

    private Evenings() {}

    static int rises() {
        return Balance.get().beam().duskTicks() + Balance.get().beam().fadeTicks() / 2;
    }

    static Optional<Person> near(ServerLevel level, BlockPos fire, Person.Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(fire).inflate(LOOK_BLOCKS), person -> person.isAlive() && person.who() == who).stream().findFirst();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (!trip.begun() || trip.nobodyYet() || server.getTickCount() % CHECK_TICKS != 0 || !server.overworld().areEntitiesLoaded(ChunkPos.asLong(trip.begin()))) {
            return;
        }
        ServerLevel level = server.overworld();
        Optional<Person> man = near(level, trip.begin(), Person.Who.WAYFARER);
        Optional<Person> stranger = near(level, trip.begin(), Person.Who.STRANGER);
        if (level.getDayTime() >= DAWN_TICKS) {
            if (trip.evening() != Trip.Evening.BURIED) {
                bury(level, trip, man);
            }
            stranger.filter(person -> !person.leaving()).ifPresent(person -> person.leave(away(level, trip), false));
            return;
        }
        switch (trip.evening()) {
            case TALKING -> man.ifPresentOrElse(person -> dying(level, trip, person), () -> trip.evening(Trip.Evening.BURIED));
            case DYING -> man.ifPresent(person -> lastWords(level, trip, person));
            case DEAD -> stranger.ifPresentOrElse(person -> digs(level, trip, person, man), () -> comes(level, trip));
            case BURIED -> {}
        }
    }

    private static Vec3 away(ServerLevel level, Trip trip) {
        return Vec3.atCenterOf(trip.begin()).subtract(Vec3.atCenterOf(Beams.first(level.getServer())));
    }

    private static boolean alone(ServerLevel level, BlockPos fire) {
        return level.getNearestPlayer(fire.getX(), fire.getY(), fire.getZ(), ALONE_BLOCKS, false) == null;
    }

    private static void dying(ServerLevel level, Trip trip, Person man) {
        if (level.getDayTime() >= rises() + LAST_WORDS_TICKS) {
            Talks.stop(man);
            trip.evening(Trip.Evening.DYING);
            return;
        }
        Player near = level.getNearestPlayer(man, Balance.get().talk().startBlocks());
        if (greeted || near == null || near.isSpectator() || level.getDayTime() >= rises()) {
            return;
        }
        greeted = true;
        Talk talk = Talk.with(man);
        talk.say(Voice.WAYFARER, "wayfarer.wayfarer.smoke").ask(
                new Answer("wayfarer.wayfarer.ask.hurt", () -> talk.say(Voice.WAYFARER, "wayfarer.wayfarer.old").say(Voice.WAYFARER, "wayfarer.wayfarer.fire").say(Voice.WAYFARER, "wayfarer.wayfarer.stones")),
                new Answer("wayfarer.wayfarer.ask.who", () -> talk.say(Voice.WAYFARER, "wayfarer.wayfarer.last").say(Voice.WAYFARER, "wayfarer.wayfarer.fire").say(Voice.WAYFARER, "wayfarer.wayfarer.stones")));
        Talks.start(talk);
    }

    private static void lastWords(ServerLevel level, Trip trip, Person man) {
        if (Talks.about(man)) {
            return;
        }
        if (alone(level, trip.begin())) {
            dies(level, trip, man);
        } else {
            Talks.start(Talk.with(man).reach(ALONE_BLOCKS).say(Voice.WAYFARER, "wayfarer.wayfarer.lights").then(() -> dies(level, trip, man)));
        }
    }

    private static void dies(ServerLevel level, Trip trip, Person man) {
        man.posture(Person.Posture.DEAD);
        trip.evening(Trip.Evening.DEAD);
        dead = 0;
        level.playSound(null, man.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 0.6f, 0.6f);
    }

    public static void offered(Person man, ServerPlayer by) {
        boolean kind = by.getMainHandItem().has(DataComponents.FOOD) || by.getMainHandItem().has(DataComponents.POTION_CONTENTS);
        if (kind && !offered && man.posture() != Person.Posture.DEAD && !Talks.about(man)) {
            offered = true;
            Talks.start(Talk.with(man).say(Voice.WAYFARER, "wayfarer.wayfarer.keep"));
        }
    }

    private static void comes(ServerLevel level, Trip trip) {
        dead += CHECK_TICKS;
        if (dead < COMES_TICKS) {
            return;
        }
        dead = 0;
        Vec3 from = Vec3.atCenterOf(trip.begin()).add(away(level, trip).normalize().yRot((float) Math.toRadians(40)).scale(COMES_BLOCKS));
        BlockPos ground = Land.ground(level, (int) Math.floor(from.x), (int) Math.floor(from.z)).above();
        Vec3 at = Campfires.beside(level, ground).orElse(Vec3.atBottomCenterOf(ground));
        Works.spawn(level, Things.PERSON.get(), at, Compasses.yaw(at, Vec3.atCenterOf(trip.begin())), person -> person.who(Person.Who.STRANGER));
    }

    private static void digs(ServerLevel level, Trip trip, Person stranger, Optional<Person> man) {
        if (Talks.about(stranger) || blows > 0) {
            return;
        }
        BlockPos body = man.map(Person::blockPosition).orElse(trip.begin());
        dead += CHECK_TICKS;
        if (alone(level, trip.begin()) || man.isEmpty()) {
            bury(level, trip, man);
            seat(level, trip, stranger);
        } else if (stranger.blockPosition().closerThan(body, ARRIVED_BLOCKS) || dead > LATE_TICKS) {
            stranger.getNavigation().stop();
            Talks.start(Talk.with(stranger).reach(ALONE_BLOCKS).say(Voice.STRANGER, "stranger.wayfarer.saw").say(Voice.STRANGER, "stranger.wayfarer.dig").then(() -> blows = DIG_BLOWS * DIG_TICKS));
        } else if (stranger.getNavigation().isDone() || dead % (CHECK_TICKS * 4) == 0) {
            stranger.getNavigation().moveTo(body.getX() + 0.5, body.getY(), body.getZ() + 0.5, 1, WALK_PACE);
        }
    }

    @SubscribeEvent
    static void dig(ServerTickEvent.Post event) {
        if (blows == 0) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        Trip trip = Trip.of(event.getServer());
        Optional<Person> man = near(level, trip.begin(), Person.Who.WAYFARER);
        Optional<Person> stranger = near(level, trip.begin(), Person.Who.STRANGER);
        blows--;
        BlockPos body = man.map(Person::blockPosition).orElse(trip.begin());
        if (blows % DIG_TICKS == 0) {
            level.playSound(null, body, SoundEvents.SHOVEL_FLATTEN, SoundSource.NEUTRAL, 1, 0.8f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), body.getX() + 0.5, body.getY() + 0.3, body.getZ() + 0.5, 24, 0.5, 0.2, 0.5, 0.1);
            stranger.ifPresent(person -> {
                person.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(body));
                person.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            });
        }
        if (blows == 0) {
            bury(level, trip, man);
            stranger.ifPresent(person -> {
                seat(level, trip, person);
                greeted = false;
                speak(person);
            });
        }
    }

    private static void seat(ServerLevel level, Trip trip, Person stranger) {
        BlockPos opposite = seat(trip.begin(), away(level, trip).scale(-1), STRANGER_DEGREES);
        BlockPos ground = Land.ground(level, opposite.getX(), opposite.getZ());
        stranger.teleportTo(ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5);
        stranger.posture(Person.Posture.SITTING);
        stranger.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(trip.begin()));
        stranger.setYBodyRot(stranger.getYRot());
    }

    static BlockPos seatOfTheMan(BlockPos fire, Vec3 way) {
        return seat(fire, way, MAN_DEGREES);
    }

    private static BlockPos seat(BlockPos fire, Vec3 way, int degrees) {
        return BlockPos.containing(Vec3.atCenterOf(fire).add(Vec3.directionFromRotation(0, Compasses.yaw(Vec3.ZERO, way) + degrees).scale(SEAT_BLOCKS)));
    }

    static void bury(ServerLevel level, Trip trip, Optional<Person> man) {
        BlockPos place = man.map(Person::blockPosition).orElseGet(() -> seatOfTheMan(trip.begin(), away(level, trip).scale(-1)));
        man.ifPresent(person -> {
            Talks.stop(person);
            person.discard();
        });
        Vec3 out = Vec3.atCenterOf(place).subtract(Vec3.atCenterOf(trip.begin()));
        Direction head = Direction.getNearest(out.x, 0, out.z);
        for (int along = 0; along <= 2; along++) {
            BlockPos ground = Land.ground(level, place.relative(head, along).getX(), place.relative(head, along).getZ());
            for (Direction aside : new Direction[] {head.getClockWise(), head.getCounterClockWise()}) {
                BlockPos beside = Land.ground(level, ground.relative(aside).getX(), ground.relative(aside).getZ());
                if (Works.mix(beside, 3) != 0 && !beside.equals(trip.begin().below())) {
                    level.setBlockAndUpdate(beside, Blocks.COARSE_DIRT.defaultBlockState());
                }
            }
            level.setBlockAndUpdate(ground, Blocks.COARSE_DIRT.defaultBlockState());
            Block stone = along == 1 ? Blocks.MOSSY_COBBLESTONE_SLAB : Blocks.COBBLESTONE_SLAB;
            if (along < 2) {
                level.setBlockAndUpdate(ground.above(), stone.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            } else {
                level.setBlockAndUpdate(ground.above(), Blocks.COBBLESTONE_WALL.defaultBlockState());
                level.setBlockAndUpdate(ground.above(2), Blocks.STONE_BUTTON.defaultBlockState().setValue(net.minecraft.world.level.block.ButtonBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
            }
        }
        trip.evening(Trip.Evening.BURIED);
    }

    static void speak(Person stranger) {
        if (Talks.about(stranger) || !(stranger.level() instanceof ServerLevel level) || Trip.of(level.getServer()).evening() != Trip.Evening.BURIED) {
            return;
        }
        Talk talk = Talk.with(stranger);
        if (!greeted) {
            talk.say(Voice.STRANGER, "stranger.wayfarer.sit").say(Voice.STRANGER, "stranger.wayfarer.light");
        }
        greeted = true;
        Talks.start(ask(Trip.of(level.getServer()), talk.say(Voice.STRANGER, "stranger.wayfarer.bridge")));
    }

    private static Talk ask(Trip trip, Talk talk) {
        List<Answer> answers = new ArrayList<>();
        if (!trip.said("stranger.who")) {
            answers.add(new Answer("stranger.wayfarer.ask.who", () -> {
                trip.say("stranger.who");
                ask(trip, talk.say(Voice.STRANGER, "stranger.wayfarer.who").say(Voice.STRANGER, "stranger.wayfarer.waits"));
            }));
        }
        if (!trip.said("stranger.way")) {
            answers.add(new Answer("stranger.wayfarer.ask.way", () -> {
                trip.say("stranger.way");
                ask(trip, talk.say(Voice.STRANGER, "stranger.wayfarer.way").say(Voice.STRANGER, "stranger.wayfarer.blade"));
            }));
        }
        answers.add(new Answer("stranger.wayfarer.ask.night", () -> talk.say(Voice.STRANGER, "stranger.wayfarer.fire").say(Voice.STRANGER, "stranger.wayfarer.animals")));
        return talk.ask(answers.toArray(Answer[]::new));
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        blows = 0;
        dead = 0;
        greeted = false;
        offered = false;
    }
}
