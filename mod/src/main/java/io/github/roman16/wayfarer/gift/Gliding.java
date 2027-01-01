package io.github.roman16.wayfarer.gift;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import io.github.roman16.wayfarer.jungle.Rope;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Gliding {
    private Gliding() {}

    public static boolean may(Player player, boolean gift) {
        return gift && !player.onGround() && !player.isInWater() && !player.isInLava() && !player.isPassenger() && !player.isFallFlying() && !player.getAbilities().flying && !player.isSpectator() && !player.isSleeping()
                && !player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player);
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && Motions.does(player, Motion.GLIDES)) {
            player.resetFallDistance();
            ((Rope.Floating) player.connection).wayfarer$held();
            if (!may(player, true)) {
                Motions.set(player, Motion.GLIDES, false);
            }
        }
    }
}
