package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class HalfStone {
    private HalfStone() {}

    public static boolean carried(Entity entity) {
        Entity walks = entity == null ? null : entity.getControllingPassenger() instanceof Player rider ? rider : entity;
        return walks instanceof Player player && player.getInventory().contains(stack -> stack.is(Things.HALF_STONE_ITEM.get()));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void step(VanillaGameEvent event) {
        Holder<GameEvent> what = event.getVanillaEvent();
        if ((what.is(GameEvent.STEP.key()) || what.is(GameEvent.HIT_GROUND.key()) || what.is(GameEvent.SWIM.key())) && carried(event.getCause())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void sound(PlayLevelSoundEvent.AtEntity event) {
        if (event.getSound() != null && event.getSound().value().getLocation().getPath().endsWith(".step") && carried(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void heard(PlayLevelSoundEvent.AtPosition event) {
        Vec3 at = event.getPosition();
        if (event.getSound() != null && event.getSound().value().getLocation().getPath().endsWith(".step") && event.getSource() == SoundSource.PLAYERS
                && event.getLevel().players().stream().anyMatch(player -> player.position().closerThan(at, 1) && carried(player))) {
            event.setCanceled(true);
        }
    }
}
