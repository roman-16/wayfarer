package io.github.roman16.wayfarer.gift;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown;
import io.github.roman16.wayfarer.end.LastFight;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Campfires;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class CallBells {
    private static final double MOVED = 0.4;
    private static final int TICKS_A_SECOND = 20;
    private static final Map<UUID, Going> going = new HashMap<>();

    private CallBells() {}

    private record Going(Vec3 stood, int since) {}

    private record Call(UUID by, UUID asks) {}

    public static void hand(MinecraftServer server) {
        BurnedTown town = BurnedTown.of(server);
        server.getPlayerList().getPlayers().stream().filter(player -> town.gift() && !town.given(player.getUUID())).forEach(player -> {
            town.gives(player.getUUID());
            give(player);
        });
    }

    public static void give(ServerPlayer player) {
        ItemStack bell = new ItemStack(Things.CALL_BELL.get());
        if (!player.getInventory().add(bell)) {
            player.drop(bell, false);
        }
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1, 0.8f);
    }

    private static void says(ServerPlayer player, String line) {
        player.displayClientMessage(Component.translatable("call.wayfarer." + line), true);
    }

    static void ring(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BurnedTown town = BurnedTown.of(player.server);
        long now = player.server.overworld().getDayTime();
        if (going.containsKey(player.getUUID()) || LastFight.rings(player)) {
            return;
        }
        if (level.dimension() != Level.OVERWORLD) {
            says(player, "elsewhere");
            return;
        }
        if (town.rung(player.getUUID(), now)) {
            says(player, "silent");
            return;
        }
        Optional<BlockPos> fire = Campfires.near(player);
        if (fire.isPresent()) {
            calls(player, town, fire.get());
        } else if (Campfires.last(player).isEmpty()) {
            says(player, "nowhere");
        } else {
            rings(player, 1);
            going.put(player.getUUID(), new Going(player.position(), player.tickCount));
            says(player, "stand");
        }
    }

    private static void rings(ServerPlayer player, float pitch) {
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2, pitch * 1.4f);
    }

    private static void calls(ServerPlayer player, BurnedTown town, BlockPos fire) {
        List<ServerPlayer> friends = player.server.getPlayerList().getPlayers().stream().filter(friend -> friend != player && friend.isAlive() && !friend.isSpectator()).toList();
        if (friends.isEmpty()) {
            says(player, "nobody");
            return;
        }
        town.ring(player.getUUID(), player.server.overworld().getDayTime());
        rings(player, 1);
        says(player, "calls");
        int until = player.server.getTickCount() + Balance.get().bell().asksSeconds() * TICKS_A_SECOND;
        for (ServerPlayer friend : friends) {
            friend.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1, 1.4f);
            Talk talk = Talk.only(friend, new Call(player.getUUID(), friend.getUUID()), () -> player.server.getTickCount() > until);
            talk.say(Voice.NARRATOR, "call.wayfarer.asks", player.getDisplayName());
            Talks.start(talk.ask(new Answer("call.wayfarer.ask.come", () -> brings(friend, fire)), new Answer("call.wayfarer.ask.no", () -> says(player, "no", friend))));
        }
    }

    private static void says(ServerPlayer player, String line, ServerPlayer friend) {
        player.displayClientMessage(Component.translatable("call.wayfarer." + line, friend.getDisplayName()), true);
    }

    static boolean brings(ServerPlayer player, BlockPos fire) {
        ServerLevel level = player.server.overworld();
        level.getChunkAt(fire);
        Optional<Vec3> to = Campfires.beside(level, fire);
        if (!player.isAlive() || to.isEmpty()) {
            says(player, "blocked");
            return false;
        }
        player.stopRiding();
        puff(player);
        player.teleportTo(level, to.get().x, to.get().y, to.get().z, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        puff(player);
        return true;
    }

    private static void puff(ServerPlayer player) {
        player.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 1, player.getZ(), 24, 0.3, 0.6, 0.3, 0.01);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.2f, 1.6f);
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !going.containsKey(player.getUUID())) {
            return;
        }
        Going waits = going.get(player.getUUID());
        int ticks = player.tickCount - waits.since();
        int all = Balance.get().bell().standsSeconds() * TICKS_A_SECOND;
        if (!player.isAlive() || player.level().dimension() != Level.OVERWORLD || !player.position().closerThan(waits.stood(), MOVED)) {
            going.remove(player.getUUID());
            says(player, "moved");
            return;
        }
        if (ticks % TICKS_A_SECOND == 0) {
            player.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 0.1, player.getZ(), 4 + ticks / 8, 0.5, 0.1, 0.5, 0.01);
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8f, 0.7f + ticks * 0.005f);
        }
        if (ticks >= all) {
            going.remove(player.getUUID());
            if (Campfires.last(player).filter(fire -> brings(player, fire)).isPresent()) {
                BurnedTown.of(player.server).ring(player.getUUID(), player.server.overworld().getDayTime());
            }
        }
    }

    @SubscribeEvent
    static void hurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0 && going.remove(player.getUUID()) != null) {
            says(player, "moved");
        }
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            hand(player.server);
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        going.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        going.clear();
    }
}
