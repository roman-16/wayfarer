package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Embers {
    private static final int CHECK_TICKS = 10;
    private static final int GREETS_BLOCKS = 7;
    private static final int LOOK_BLOCKS = 32;

    private Embers() {}

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos fire = Land.ground(level, station.at().getX(), station.at().getZ()).above();
        Works.clear(level, fire, 5, 12);
        Works.trample(level, fire, 4);
        level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        Direction side = station.facing().getClockWise();
        for (int along = -1; along <= 1; along++) {
            BlockPos log = Land.ground(level, fire.relative(side, 3).relative(station.facing(), along).getX(), fire.relative(side, 3).relative(station.facing(), along).getZ()).above();
            level.setBlockAndUpdate(log, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, station.facing().getAxis()));
        }
        BlockPos seat = Land.ground(level, fire.relative(station.facing(), 2).getX(), fire.relative(station.facing(), 2).getZ()).above();
        Vec3 at = Vec3.atBottomCenterOf(seat);
        Works.spawn(level, Things.PERSON.get(), at, station.facing().getOpposite().toYRot(), person -> {
            person.who(Person.Who.STRANGER);
            person.posture(Person.Posture.SITTING);
        });
        return fire;
    }

    public static boolean his(ServerLevel level, Person stranger) {
        return Trip.of(level.getServer()).station(Trip.Kind.EMBERS).filter(station -> station.raised() && stranger.blockPosition().closerThan(station.at(), LOOK_BLOCKS)).isPresent();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || trip.said("stranger.met")) {
            return;
        }
        ServerLevel level = server.overworld();
        trip.station(Trip.Kind.EMBERS).filter(Trip.Station::raised).filter(station -> level.isLoaded(station.at())).flatMap(station -> Evenings.near(level, station.at(), Person.Who.STRANGER)).ifPresent(stranger -> {
            if (level.getNearestPlayer(stranger, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player)) {
                speak(level, stranger);
            }
        });
    }

    static void speak(ServerLevel level, Person stranger) {
        Trip trip = Trip.of(level.getServer());
        if (Talks.about(stranger) || stranger.leaving()) {
            return;
        }
        Talk talk = Talk.with(stranger);
        if (trip.said("stranger.turned")) {
            Talks.start(talk.say(Voice.STRANGER, "stranger.wayfarer.wrote"));
            return;
        }
        trip.say("stranger.met");
        talk.say(Voice.STRANGER, "stranger.wayfarer.again").ask(
                new Answer("stranger.wayfarer.ask.read", () -> talk.say(Voice.STRANGER, "stranger.wayfarer.page").say(Voice.STRANGER, "stranger.wayfarer.found").say(Voice.STRANGER, "stranger.wayfarer.buried").ask(
                        new Answer("stranger.wayfarer.ask.go", () -> talk.say(Voice.STRANGER, "stranger.wayfarer.soup").then(() -> {
                            trip.say("stranger.gone");
                            stranger.leave(stranger.position().subtract(level.players().getFirst().position()), false);
                        })),
                        new Answer("stranger.wayfarer.ask.write", () -> talk.say(Voice.STRANGER, "stranger.wayfarer.what").ask(
                                lie(trip, talk, "sea"), lie(trip, talk, "died"), lie(trip, talk, "sheep"))))),
                new Answer("stranger.wayfarer.ask.night", () -> talk.say(Voice.STRANGER, "stranger.wayfarer.quiet")));
        Talks.start(talk);
    }

    private static Answer lie(Trip trip, Talk talk, String lie) {
        return new Answer("stranger.wayfarer.ask." + lie, () -> talk.say(Voice.STRANGER, "stranger.wayfarer." + lie).then(() -> {
            trip.say("stranger.turned");
            trip.say("stranger.lie." + lie);
        }).say(Voice.STRANGER, "stranger.wayfarer.better"));
    }
}
