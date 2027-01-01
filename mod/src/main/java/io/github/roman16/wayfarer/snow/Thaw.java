package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Bags;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Thaw {
    private static final double RINGS_A_TICK = 0.25;
    private static final int HEARD_BLOCKS = 12;
    private static final int PETALS_EVERY = 6;
    private static final int SEEN_BLOCKS = 12;
    private static final int SOUND_EVERY = 5;

    private static Deque<Map.Entry<BlockPos, BlockState>> changes;
    private static double reaches;

    private Thaw() {}

    public static void touch(ServerLevel level, BlockPos at, Player by) {
        Snow snow = Snow.of(level.getServer());
        if (snow.tarn().isEmpty() || !(by instanceof ServerPlayer player)) {
            return;
        }
        snow.seeShard();
        if (!snow.home()) {
            take(level, snow, at, player);
            return;
        }
        if (Talks.about(at) || turning()) {
            return;
        }
        Talk talk = Talk.at(level, at, HEARD_BLOCKS).say(Voice.NARRATOR, "snow.wayfarer.warm");
        Talks.start(talk.ask(new Answer("snow.wayfarer.ask.leave", () -> {}), new Answer("snow.wayfarer.ask.take", () -> talk.then(() -> {
            if (player.isAlive() && snow.home() && !turning()) {
                take(level, snow, at, player);
            }
        }))));
    }

    static void take(ServerLevel level, Snow snow, BlockPos at, ServerPlayer player) {
        if (!level.getBlockState(at).is(Things.SNOW_SHARD.get())) {
            return;
        }
        snow.home(false);
        Shards.grab(level, at, player, snow, Things.SNOW_SHARD_IN_HAND.get());
        snow.give();
        snow.show(level.getServer());
        turn(level, snow);
    }

    static boolean carries(ServerPlayer player) {
        return player.getInventory().contains(Things.SNOW_SHARD_IN_HAND.get()::in);
    }

    static boolean bring(ServerLevel level, Snow snow, ServerPlayer player) {
        Optional<Tarn> tarn = snow.glen();
        if (tarn.isEmpty() || snow.home() || !Bags.takes(player, Things.SNOW_SHARD_IN_HAND.get())) {
            return false;
        }
        BlockPos at = Glen.pedestal(tarn.get());
        level.setBlockAndUpdate(at, Things.SNOW_SHARD.get().defaultBlockState());
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, 0.8f);
        level.playSound(null, at, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 1.2f);
        snow.home(true);
        snow.giveBack(level.getDayTime());
        snow.show(level.getServer());
        turn(level, snow);
        return true;
    }

    static boolean turning() {
        return changes != null;
    }

    private static void turn(ServerLevel level, Snow snow) {
        snow.glen().filter(tarn -> snow.home() != snow.green()).ifPresent(tarn -> {
            changes = new ArrayDeque<>(Glen.turn(level, tarn, snow.home()));
            reaches = 0;
        });
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Snow snow = Snow.of(server);
        Optional<Tarn> tarn = snow.glen();
        if (tarn.isEmpty() || !Land.loaded(level, tarn.get().glen(), Glen.REACH)) {
            return;
        }
        if (changes == null) {
            if (snow.home() != snow.green()) {
                turn(level, snow);
            } else if (!snow.done() && !snow.shardSeen() && level.getNearestPlayer(tarn.get().shard().getX(), tarn.get().shard().getY(), tarn.get().shard().getZ(), SEEN_BLOCKS, false) != null) {
                snow.seeShard();
            }
            return;
        }
        reaches += RINGS_A_TICK;
        List<BlockPos> turned = new ArrayList<>();
        while (!changes.isEmpty() && Glen.away(tarn.get(), changes.peek().getKey()) <= reaches) {
            Map.Entry<BlockPos, BlockState> change = changes.poll();
            level.setBlock(change.getKey(), change.getValue(), Works.FLAGS);
            turned.add(change.getKey());
        }
        show(level, snow, turned);
        if (changes.isEmpty()) {
            changes = null;
            snow.thaw(snow.home());
            Climes.glen(level, tarn.get(), snow.home());
        }
    }

    private static void show(ServerLevel level, Snow snow, List<BlockPos> turned) {
        if (turned.isEmpty()) {
            return;
        }
        for (int each = 0; each < turned.size(); each += PETALS_EVERY) {
            BlockPos at = turned.get(each);
            level.sendParticles(snow.home() ? each % 2 == 0 ? ParticleTypes.CHERRY_LEAVES : ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SNOWFLAKE, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 1, 0.4, 0.4, 0.4, 0.01);
        }
        if (level.getGameTime() % SOUND_EVERY == 0) {
            BlockPos at = turned.get(level.random.nextInt(turned.size()));
            level.playSound(null, at, snow.home() ? SoundEvents.AZALEA_LEAVES_PLACE : SoundEvents.POWDER_SNOW_PLACE, SoundSource.BLOCKS, 1.4f, 0.8f + level.random.nextFloat() * 0.4f);
            level.playSound(null, at, snow.home() ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.PLAYER_HURT_FREEZE, SoundSource.BLOCKS, 0.6f, 0.8f + level.random.nextFloat() * 0.4f);
        }
    }

    static void finish(ServerLevel level) {
        Snow snow = Snow.of(level.getServer());
        while (changes != null) {
            Map.Entry<BlockPos, BlockState> change = changes.poll();
            if (change == null) {
                changes = null;
                snow.thaw(snow.home());
                snow.glen().ifPresent(tarn -> Climes.glen(level, tarn, snow.home()));
            } else {
                level.setBlock(change.getKey(), change.getValue(), Works.FLAGS);
            }
        }
    }

    @SubscribeEvent
    static void places(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Things.SNOW_SHARD_IN_HAND.get().in(player.getMainHandItem())) {
            return;
        }
        Snow snow = Snow.of(player.server);
        boolean pedestal = player.level().dimension() == Level.OVERWORLD && snow.glen().map(Glen::pedestal).filter(at -> event.getPos().equals(at.below()) || event.getPos().equals(at.below(2))).isPresent();
        if (pedestal && bring(player.serverLevel(), snow, player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    static void forget() {
        changes = null;
        reaches = 0;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
