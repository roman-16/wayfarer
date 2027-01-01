package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.gift.Motions;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import io.github.roman16.wayfarer.gift.Sliding;
import io.github.roman16.wayfarer.jungle.Rope;
import io.github.roman16.wayfarer.snow.Snow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
final class Sliders {
    private static final double AHEAD = 2.5;
    private static final double BRAKES = 0.125;
    private static final double SLOWEST = 0.08;
    private static final int DEEPEST = 6;
    private static final int LOSES_TICKS = 5;
    private static int lost;
    private static boolean pressed;
    private static boolean slides;
    private static Vec3 speed = Vec3.ZERO;
    private static Vec3 before = Vec3.ZERO;

    private Sliders() {}

    static boolean slides() {
        return slides;
    }

    @SubscribeEvent
    static void move(MovementInputUpdateEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(event.getEntity() instanceof LocalPlayer player) || player != minecraft.player) {
            return;
        }
        Vec3 moved = player.position().subtract(before).multiply(1, 0, 1);
        before = player.position();
        boolean sneaks = minecraft.options.keyShift.isDown();
        boolean may = sneaks && Sliding.may(player, Snow.known().gift()) && !Rope.held(player) && !Gliders.glides();
        Balance.Slide balance = Balance.get().slide();
        if (!slides && may && !pressed && player.onGround() && player.isSprinting() && moved.length() >= balance.starts() && Sliding.slippery(Sliding.under(player))) {
            speed = moved.normalize().scale(Math.max(moved.length(), balance.kicks()));
            turn(player, true);
        } else if (slides && !may) {
            turn(player, false);
        }
        pressed = sneaks;
        if (slides) {
            slide(player, event.getInput(), moved, balance);
        }
    }

    private static void turn(LocalPlayer player, boolean now) {
        slides = now;
        lost = 0;
        Sliding.sits(player, now);
        PacketDistributor.sendToServer(new Motions.Moves(Motion.SLIDES, now));
    }

    private static void slide(LocalPlayer player, Input input, Vec3 moved, Balance.Slide balance) {
        input.shiftKeyDown = false;
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        lost = player.horizontalCollision && moved.length() < speed.length() / 2 ? lost + 1 : 0;
        if (player.onGround()) {
            BlockState under = Sliding.under(player);
            boolean slippery = Sliding.slippery(under);
            Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
            Vec3 way = speed.normalize().lerp(look, look.dot(speed.normalize()) > -0.5 ? balance.steers() : 0).normalize();
            double slows = !slippery ? BRAKES : Sliding.icy(under) ? balance.slowsOnIce() : balance.slowsOnSnow();
            double fast = speed.length() * (1 - slows) + Mth.clamp(falls(player, way), -1, 1) * balance.gains();
            speed = way.scale(Math.min(balance.fastest(), fast));
            if (fast < SLOWEST || lost > LOSES_TICKS) {
                turn(player, false);
                return;
            }
        }
        player.setDeltaMovement(speed.x, player.getDeltaMovement().y, speed.z);
    }

    private static double falls(LocalPlayer player, Vec3 way) {
        double ahead = floor(player, player.position().add(way.scale(AHEAD)));
        double behind = floor(player, player.position().subtract(way.scale(AHEAD)));
        return (behind - ahead) / (AHEAD * 2);
    }

    private static double floor(LocalPlayer player, Vec3 at) {
        BlockPos.MutableBlockPos on = BlockPos.containing(at.x, player.getY() + 2, at.z).mutable();
        for (int down = 0; down < DEEPEST; down++) {
            VoxelShape shape = player.level().getBlockState(on).getCollisionShape(player.level(), on);
            if (!shape.isEmpty()) {
                return on.getY() + shape.max(Direction.Axis.Y);
            }
            on.move(Direction.DOWN);
        }
        return on.getY();
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        slides = false;
        pressed = false;
    }
}
