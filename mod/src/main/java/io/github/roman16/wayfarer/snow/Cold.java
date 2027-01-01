package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Cold {
    private static final double FIRE_BLOCKS = 5;
    private static final int BREATHES_EVERY = 2;
    private static final int FULLY = 142;
    private static final int HURTS_TICKS = 20;
    private static final int THAWS = 2;
    private static final int THAWS_BY_FIRE = 12;
    private static final Map<UUID, Integer> chilled = new HashMap<>();

    private Cold() {}

    static int limit() {
        return Balance.get().cold().seconds() * 20;
    }

    static int of(ServerPlayer player) {
        return chilled.getOrDefault(player.getUUID(), 0);
    }

    private static boolean byAFire(ServerPlayer player) {
        return BlockPos.findClosestMatch(player.blockPosition(), (int) FIRE_BLOCKS, 3, at -> CampfireBlock.isLitCampfire(player.level().getBlockState(at))).isPresent();
    }

    private static boolean dives(ServerPlayer player) {
        return player.isInWater() && !Snow.warms(player) && !player.isCreative() && Snow.of(player.server).lake().filter(tarn -> tarn.holds(player.blockPosition())).isPresent();
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD || !player.isAlive()) {
            return;
        }
        int before = of(player);
        boolean dives = dives(player);
        if (!dives && before == 0) {
            return;
        }
        boolean chills = player.canFreeze() || player.tickCount % 2 == 0;
        int now = dives ? Math.min(limit(), before + (chills ? 1 : 0)) : Math.max(0, before - (player.tickCount % HURTS_TICKS == 0 && byAFire(player) ? THAWS_BY_FIRE * HURTS_TICKS : THAWS));
        chilled.put(player.getUUID(), now);
        player.setTicksFrozen((int) Math.ceil((double) FULLY * now / limit()));
        if (!dives) {
            return;
        }
        if (player.isUnderWater() && player.tickCount % BREATHES_EVERY == 0 && player.getAirSupply() < player.getMaxAirSupply()) {
            player.setAirSupply(player.getAirSupply() + 1);
        }
        if (now == limit() && player.tickCount % HURTS_TICKS == 0) {
            player.hurt(player.damageSources().freeze(), Balance.get().cold().hurts());
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        chilled.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void wakes(PlayerEvent.PlayerRespawnEvent event) {
        chilled.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        chilled.clear();
    }
}
