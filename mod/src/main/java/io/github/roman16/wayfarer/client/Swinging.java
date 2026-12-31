package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.jungle.Rope;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Swinging {
    private static final double CLEARS = 0.9;
    private static final double CLIMBS_OVER = 0.3;
    private static final double DRAG = 0.98;
    private static final double EASES = 0.12;
    private static final double GRAVITY = 0.08;
    private static final double GRIP = 0.9;
    private static final double ONTO = 0.2;
    private static final double SHORTEST = 1.5;
    private static final double SLACK = 0.05;
    private static final double STEP = 0.02;
    private static final double TOP = 1.2;
    private static final double VAULTS = 0.62;
    private static Vec3 before = Vec3.ZERO;
    private static boolean flies;
    private static BlockHitResult knot;
    private static Optional<Ledge> ledge = Optional.empty();
    private static double length;
    private static Vec3 speed = Vec3.ZERO;
    private static boolean spent;
    private static double taut;

    private Swinging() {}

    private record Ledge(int top, Direction onto) {}

    @SubscribeEvent
    static void move(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
            return;
        }
        Vec3 moved = player.position().subtract(before);
        before = player.position();
        if (moved.length() > Balance.get().rope().fastest() * 2) {
            moved = player.getDeltaMovement();
        }
        boolean holds = Rope.held(player) && !player.isPassenger();
        spent &= holds;
        if (ledge.isPresent()) {
            climb(player, ledge.get());
            return;
        }
        if (holds && knot == null && !spent) {
            grab(player, moved);
        }
        if (holds && knot != null && event.getInput().jumping && hand(player).distanceTo(knot.getLocation()) < SHORTEST + CLIMBS_OVER) {
            ledge = Rope.ledge(player.level(), knot).stream().mapToObj(top -> new Ledge(top, knot.getDirection().getOpposite())).findFirst();
        }
        if (ledge.isPresent()) {
            player.setDeltaMovement(0, leap(ledge.get().top() + CLIMBS_OVER - player.getY()), 0);
            knot = null;
            spent = true;
        } else if (holds && knot != null && Rope.firm(player.level(), knot.getBlockPos())) {
            swing(player, event.getInput(), moved);
        } else if (knot != null) {
            letGo(player, event.getInput(), moved);
        } else if (flies) {
            fly(player, moved);
        }
    }

    private static Vec3 hand(LocalPlayer player) {
        return player.position().add(0, player.getBbHeight() * GRIP, 0);
    }

    private static void grab(LocalPlayer player, Vec3 moved) {
        knot = Rope.aim(player.level(), player).orElse(null);
        if (knot != null) {
            length = Math.max(SHORTEST, knot.getLocation().distanceTo(hand(player)));
            taut = length * CLEARS;
            speed = moved;
        }
    }

    private static double leap(double up) {
        double first = 0;
        double risen;
        do {
            first += STEP;
            risen = 0;
            for (double now = first; now > 0; now = (now - GRAVITY) * DRAG) {
                risen += now;
            }
        } while (risen < up);
        return first;
    }

    private static void climb(LocalPlayer player, Ledge over) {
        Vec3 now = player.getDeltaMovement();
        if (player.getY() >= over.top()) {
            player.setDeltaMovement(over.onto().getStepX() * ONTO, now.y, over.onto().getStepZ() * ONTO);
        }
        if (player.onGround() || now.y < 0 && player.getY() < over.top()) {
            ledge = Optional.empty();
        }
    }

    private static void letGo(LocalPlayer player, Input input, Vec3 moved) {
        boolean top = hand(player).distanceTo(knot.getLocation()) < SHORTEST + TOP && input.jumping;
        player.setDeltaMovement(top ? new Vec3(moved.x, Math.max(moved.y, VAULTS), moved.z) : player.onGround() ? moved : speed);
        flies = !player.onGround() || top;
        knot = null;
    }

    private static void fly(LocalPlayer player, Vec3 moved) {
        if (player.onGround() || player.isInWater() || player.getAbilities().flying || player.isFallFlying() || player.isPassenger() || player.horizontalCollision) {
            flies = false;
            return;
        }
        double flown = Balance.get().rope().flies();
        player.setDeltaMovement(moved.x * flown, player.getDeltaMovement().y, moved.z * flown);
    }

    private static void reel(LocalPlayer player, Input input, double away) {
        double reels = Balance.get().rope().reels();
        if (input.jumping && !player.onGround()) {
            length = Math.max(SHORTEST, length - reels);
        } else if (input.shiftKeyDown) {
            length = Math.min(Balance.get().rope().reachBlocks(), length + reels);
            taut = length;
        } else if (length > Math.max(SHORTEST, taut)) {
            length = Math.max(Math.max(SHORTEST, taut), length - EASES);
        }
        if (away < length - SLACK && !input.shiftKeyDown) {
            length = Math.max(Math.max(SHORTEST, away), length - EASES);
        }
    }

    private static void swing(LocalPlayer player, Input input, Vec3 moved) {
        Vec3 hand = hand(player);
        Vec3 off = hand.subtract(knot.getLocation());
        double away = off.length();
        reel(player, input, away);
        if (player.onGround() && away <= length && !input.jumping) {
            speed = moved;
            return;
        }
        if (player.horizontalCollision) {
            speed = new Vec3(moved.x, speed.y, moved.z);
        }
        if (player.verticalCollision) {
            speed = new Vec3(speed.x, moved.y, speed.z);
        }
        Balance.Rope balance = Balance.get().rope();
        double forward = (input.up ? 1 : 0) - (input.down ? 1 : 0);
        double left = (input.left ? 1 : 0) - (input.right ? 1 : 0);
        speed = speed.scale(balance.keeps()).add(0, -GRAVITY, 0).add(Vec3.directionFromRotation(0, player.getYRot()).scale(forward * balance.pumps())).add(Vec3.directionFromRotation(0, player.getYRot() - 90).scale(left * balance.pumps()));
        Vec3 out = off.normalize();
        double pulls = speed.dot(out);
        if (away >= length - SLACK && pulls > 0) {
            speed = speed.subtract(out.scale(pulls));
        }
        if (speed.length() > balance.fastest()) {
            speed = speed.normalize().scale(balance.fastest());
        }
        Vec3 next = hand.add(speed);
        Vec3 reached = next.subtract(knot.getLocation());
        if (reached.length() > length) {
            next = knot.getLocation().add(reached.normalize().scale(length));
            Vec3 turned = reached.normalize();
            Vec3 along = speed.subtract(turned.scale(speed.dot(turned)));
            speed = along.lengthSqr() < 1.0E-6 ? along : along.normalize().scale(speed.length());
        }
        Vec3 gone = next.subtract(hand);
        player.setDeltaMovement(gone.length() > balance.fastest() ? gone.normalize().scale(balance.fastest()) : gone);
        if (player.onGround() && gone.y > 0) {
            player.setOnGround(false);
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        flies = false;
        knot = null;
        ledge = Optional.empty();
        spent = false;
    }
}
