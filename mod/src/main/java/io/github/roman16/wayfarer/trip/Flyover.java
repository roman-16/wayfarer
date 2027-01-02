package io.github.roman16.wayfarer.trip;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.end.LastEvening;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Flyover {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int AT_A_STATION = 64;
    private static final int CHECK_TICKS = 40;
    private static final int HERD_BLOCKS = 40;
    private static final int OPEN_BLOCKS = 12;
    private static final int RUN_BLOCKS = 24;
    private static final int TICKS_A_SECOND = 20;
    private static final double PANIC = 2;
    private static int coming;
    private static PassingDragon flying;
    private static Vec3 seenAt = Vec3.ZERO;
    private static UUID watched = Util.NIL_UUID;
    private static Vec3 way = Vec3.ZERO;

    private Flyover() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        boolean known = Truth.of(server).known();
        if (!trip.begun() || Regions.done(server) > 0 && !known || Ending.of(server).fate() == Ending.Fate.KILLED || LastEvening.busy()) {
            return;
        }
        ServerLevel level = server.overworld();
        if (coming > 0) {
            warn(level);
            if (--coming == 0) {
                Vec3 over = Optional.ofNullable(level.getPlayerByUUID(watched)).map(Player::position).orElse(seenAt);
                LOGGER.info("the dragon flies over {}", BlockPos.containing(over).toShortString());
                flying = known ? PassingDragon.greet(level, over, way, () -> passes(server, trip)) : PassingDragon.fly(level, over, way, trip::dragonFlies);
            }
        } else if ((known ? level.getGameTime() >= trip.passesAgain() : !trip.dragonFlown()) && (flying == null || flying.isRemoved()) && server.getTickCount() % CHECK_TICKS == 0) {
            watched(level, trip).ifPresent(player -> {
                coming = Balance.get().dragon().warningSeconds() * TICKS_A_SECOND;
                double angle = level.getRandom().nextDouble() * Math.PI * 2;
                way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                watched = player.getUUID();
                seenAt = player.position();
            });
        }
    }

    private static void passes(MinecraftServer server, Trip trip) {
        trip.passed(server.overworld().getGameTime() + (long) Balance.get().dragon().passesDays() * Level.TICKS_PER_DAY);
        if (!trip.said("dragon.passed") && !Talks.about(Voice.WAYFARER)) {
            trip.say("dragon.passed");
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.DRAGON, "dragon.wayfarer.passed"));
        }
    }

    private static Optional<ServerPlayer> watched(ServerLevel level, Trip trip) {
        Balance.Dragon balance = Balance.get().dragon();
        long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
        if (time < balance.fromTick() || time > balance.untilTick()) {
            return Optional.empty();
        }
        List<ServerPlayer> open = level.getPlayers(player -> player.isAlive() && !player.isSpectator()
                && player.blockPosition().distSqr(trip.begin()) >= (double) balance.afterBlocks() * balance.afterBlocks() && open(level, player.blockPosition())
                && Regions.all(level.getServer()).stream().flatMap(region -> region.beam().stream()).noneMatch(beam -> Math.hypot(beam.getX() - player.getX(), beam.getZ() - player.getZ()) < AT_A_STATION * 2.0)
                && Arrays.stream(Trip.Kind.values()).flatMap(kind -> trip.station(kind).stream()).noneMatch(station -> player.blockPosition().closerThan(station.at(), AT_A_STATION)));
        return open.stream().findFirst();
    }

    private static boolean open(ServerLevel level, BlockPos at) {
        int clear = 0;
        for (int dx = -OPEN_BLOCKS; dx <= OPEN_BLOCKS; dx += OPEN_BLOCKS) {
            for (int dz = -OPEN_BLOCKS; dz <= OPEN_BLOCKS; dz += OPEN_BLOCKS) {
                clear += level.canSeeSky(at.offset(dx, 2, dz)) ? 1 : 0;
            }
        }
        return clear >= 6 && level.canSeeSky(at.above());
    }

    private static void warn(ServerLevel level) {
        if (coming % TICKS_A_SECOND != 0) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            for (Animal animal : level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(HERD_BLOCKS), animal -> !animal.isVehicle() && !animal.isLeashed())) {
                Vec3 to = animal.position().add(way.scale(RUN_BLOCKS));
                animal.getNavigation().moveTo(to.x, to.y, to.z, PANIC);
            }
            if (coming == TICKS_A_SECOND) {
                Vec3 from = player.position().subtract(way.scale(HERD_BLOCKS));
                level.playSound(null, from.x, from.y + HERD_BLOCKS, from.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 5, 0.7f);
            }
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        coming = 0;
        flying = null;
    }
}
