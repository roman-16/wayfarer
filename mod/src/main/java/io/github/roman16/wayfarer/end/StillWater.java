package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class StillWater {
    static final int SEEN_BLOCKS = 16;
    private static final String LINE = "reflection.wayfarer.";
    private static final double LOOKS = 0.9;
    private static final int AGAIN_TICKS = 1200;
    private static final int CHECK_TICKS = 10;
    private static final int HALF = 2;
    private static final int LOWER = 5;
    private static final int[] OUT = {4, 5, 6, 7, 8};
    private static final int[] TURNS = {0, 20, -20, 40, -40};
    private static final Map<UUID, Reflection> rising = new HashMap<>();
    private static final Map<UUID, Integer> waits = new HashMap<>();

    private StillWater() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        rising.entrySet().removeIf(entry -> {
            boolean gone = entry.getValue().isRemoved();
            if (gone) {
                waits.put(entry.getKey(), now + AGAIN_TICKS);
            }
            return gone;
        });
        if (now % CHECK_TICKS != 0 || Regions.done(server) < Regions.all(server).size() || Ending.of(server).fate() == Ending.Fate.SEES || LastEvening.busy() || !LastEvening.night(server.overworld())) {
            return;
        }
        ServerLevel level = server.overworld();
        for (ServerPlayer player : level.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isPassenger() && player.onGround())) {
            if (!rising.containsKey(player.getUUID()) && !Ending.of(server).faced(player.getUUID()) && waits.getOrDefault(player.getUUID(), 0) < now && !Talks.hears(player) && !Talk.fights(player)) {
                lake(level, player).ifPresent(water -> rising.put(player.getUUID(), Reflection.appears(level, water, player)));
            }
        }
    }

    static Optional<BlockPos> lake(ServerLevel level, ServerPlayer player) {
        return IntStream.of(OUT).boxed().flatMap(out -> IntStream.of(TURNS).mapToObj(turn -> player.position().add(Vec3.directionFromRotation(0, player.getYRot() + turn).scale(out)))).map(at -> surface(level, BlockPos.containing(at))).flatMap(Optional::stream)
                .filter(water -> still(level, water)).min(Comparator.comparingDouble(water -> Math.abs(water.getCenter().distanceTo(player.position()) - 5)));
    }

    private static Optional<BlockPos> surface(ServerLevel level, BlockPos from) {
        for (int down = -1; down <= LOWER; down++) {
            BlockPos at = from.below(down);
            if (water(level, at) && level.isEmptyBlock(at.above())) {
                return Optional.of(at);
            }
        }
        return Optional.empty();
    }

    private static boolean water(ServerLevel level, BlockPos at) {
        return level.getFluidState(at).is(FluidTags.WATER) && level.getFluidState(at).isSource();
    }

    private static boolean still(ServerLevel level, BlockPos water) {
        return !level.getBiome(water).is(BiomeTags.IS_OCEAN) && !level.getBiome(water).is(BiomeTags.IS_RIVER) && level.canSeeSky(water.above())
                && BlockPos.betweenClosedStream(water.offset(-HALF, 0, -HALF), water.offset(HALF, 0, HALF)).allMatch(at -> water(level, at) && level.isEmptyBlock(at.above()))
                && BlockPos.betweenClosedStream(water.offset(-1, -1, -1), water.offset(1, -1, 1)).allMatch(at -> water(level, at));
    }

    static boolean looksAt(ServerPlayer player, Reflection reflection) {
        return player.getLookAngle().dot(reflection.position().subtract(player.getEyePosition()).normalize()) > LOOKS;
    }

    static void says(MinecraftServer server, String line) {
        if (!Talks.about(Voice.WAYFARER) && !Trip.of(server).said("reflection." + line)) {
            Trip.of(server).say("reflection." + line);
            Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.DRAGON, LINE + line));
        }
    }

    static void beaten(ServerLevel level, ServerPlayer player, BlockPos lake) {
        boolean first = Ending.of(level.getServer()).faces(player.getUUID());
        if (first) {
            BlockPos ground = Land.ground(level, player.getBlockX(), player.getBlockZ());
            ItemEntity shield = new ItemEntity(level, player.getX(), ground.getY() + 1.2, player.getZ(), new ItemStack(Things.STILL_SHIELD.get()));
            shield.setUnlimitedLifetime();
            shield.setDefaultPickUpDelay();
            level.addFreshEntity(shield);
        }
        says(level.getServer(), "gone");
    }

    static boolean faces(ServerPlayer player) {
        return rising.containsKey(player.getUUID());
    }

    static void forget() {
        rising.values().forEach(Reflection::discard);
        rising.clear();
        waits.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        rising.clear();
        waits.clear();
    }
}
