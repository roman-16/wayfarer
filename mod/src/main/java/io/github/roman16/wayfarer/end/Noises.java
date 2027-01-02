package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Wayfarer;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Noises {
    public static final double LOUD = 64;
    private static final double SHOUT = 48;
    private static final double SPRINTS = 2;
    private static final Map<ResourceKey<GameEvent>, Integer> HEARD = Map.ofEntries(heard(GameEvent.BLOCK_ACTIVATE, 24), heard(GameEvent.BLOCK_CLOSE, 24), heard(GameEvent.BLOCK_DEACTIVATE, 24), heard(GameEvent.BLOCK_DESTROY, 24), heard(GameEvent.BLOCK_OPEN, 24),
            heard(GameEvent.BLOCK_PLACE, 24), heard(GameEvent.EAT, 8), heard(GameEvent.EXPLODE, 64), heard(GameEvent.HIT_GROUND, 12), heard(GameEvent.INSTRUMENT_PLAY, 64), heard(GameEvent.JUKEBOX_PLAY, 48), heard(GameEvent.NOTE_BLOCK_PLAY, 48),
            heard(GameEvent.PROJECTILE_LAND, 32), heard(GameEvent.PROJECTILE_SHOOT, 12), heard(GameEvent.SPLASH, 16), heard(GameEvent.STEP, 10), heard(GameEvent.SWIM, 12));

    private Noises() {}

    private static Map.Entry<ResourceKey<GameEvent>, Integer> heard(Holder.Reference<GameEvent> what, int blocks) {
        return Map.entry(what.key(), blocks);
    }

    public static void make(ServerPlayer by, double blocks) {
        LastFight.hears(by.serverLevel(), by.position(), blocks, by);
    }

    @SubscribeEvent
    static void happens(VanillaGameEvent event) {
        if (!LastFight.rages() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Integer blocks = BuiltInRegistries.GAME_EVENT.getResourceKey(event.getVanillaEvent().value()).map(HEARD::get).orElse(null);
        Entity cause = event.getCause() instanceof TraceableEntity thrown && thrown.getOwner() != null ? thrown.getOwner() : event.getCause();
        if (blocks == null || cause instanceof LastDragon || cause != null && !(cause instanceof ServerPlayer)) {
            return;
        }
        Vec3 at = event.getEventPosition();
        LastFight.hears(level, at, blocks * (cause != null && cause.isSprinting() ? SPRINTS : 1), cause instanceof ServerPlayer player && player.position().closerThan(at, 3) ? player : null);
    }

    @SubscribeEvent
    static void shouts(ServerChatEvent event) {
        make(event.getPlayer(), SHOUT);
    }
}
