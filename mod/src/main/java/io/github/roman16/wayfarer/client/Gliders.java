package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.jungle.Rope;
import io.github.roman16.wayfarer.mountain.Gliding;
import io.github.roman16.wayfarer.mountain.Mountains;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Gliders {
    private static final double GRAVITY = 0.08;
    private static final double SINKING_DRAG = 0.98;
    private static final double STARTS_BLOCKS = 1.5;
    private static final double TURNS = 0.125;
    private static final double WAY_DRAG = 0.91;
    private static final Set<Integer> others = new HashSet<>();
    private static boolean glides;
    private static boolean pressed;

    private Gliders() {}

    public static void show(Gliding.Shown shown) {
        if (shown.now()) {
            others.add(shown.player());
        } else {
            others.remove(shown.player());
        }
    }

    static boolean glides(Player player) {
        return player == Minecraft.getInstance().player ? glides : others.contains(player.getId());
    }

    @SubscribeEvent
    static void move(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
            return;
        }
        boolean jump = event.getInput().jumping;
        boolean may = Gliding.may(player, Mountains.known().gift()) && !Rope.held(player);
        boolean now = jump && may && !player.horizontalCollision && (glides || !pressed && player.level().noCollision(player, player.getBoundingBox().move(0, -STARTS_BLOCKS, 0)));
        pressed = jump;
        if (now != glides) {
            glides = now;
            PacketDistributor.sendToServer(new Gliding.Glides(now));
            if (now) {
                player.playSound(SoundEvents.ARMOR_EQUIP_ELYTRA.value(), 0.7f, 1.2f);
            }
        }
        if (glides) {
            Balance.Glide balance = Balance.get().glide();
            Vec3 speed = player.getDeltaMovement();
            Vec3 way = Vec3.directionFromRotation(0, player.getYRot()).scale(balance.fast());
            double x = speed.x / WAY_DRAG;
            double z = speed.z / WAY_DRAG;
            double y = speed.y / SINKING_DRAG + GRAVITY;
            player.setDeltaMovement(Mth.lerp(TURNS, x, way.x), Mth.lerp(TURNS * 2, y, -balance.sinks()), Mth.lerp(TURNS, z, way.z));
            player.resetFallDistance();
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        glides = false;
        others.clear();
        pressed = false;
    }
}
