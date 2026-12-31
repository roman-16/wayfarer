package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.Balance;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Gusts {
    private static final double BEHIND = 3.5;
    private static final double[] SQUATTING = {0.5};
    private static final double[] STANDING = {0.5, 1.3};
    private static final int EASES_TICKS = 8;

    private Gusts() {}

    private static Balance.Wind balance() {
        return Balance.get().wind();
    }

    private static int cycle() {
        return balance().calmTicks() + balance().flutterTicks() + balance().gustTicks();
    }

    public static long gust(long gameTime) {
        return Math.floorDiv(gameTime, cycle());
    }

    public static double flutter(double gameTime) {
        double now = Mth.positiveModulo(gameTime, cycle()) - balance().calmTicks();
        return now < 0 ? 0 : Math.min(1, Math.min(now, balance().flutterTicks() + balance().gustTicks() - now) / EASES_TICKS);
    }

    public static double blows(double gameTime) {
        double now = Mth.positiveModulo(gameTime, cycle()) - balance().calmTicks() - balance().flutterTicks();
        return now < 0 ? 0 : Mth.clamp(Math.min(now, balance().gustTicks() - now) / EASES_TICKS, 0, 1);
    }

    public static boolean sheltered(Level level, Entity entity, Vec3 wind) {
        if (!level.canSeeSky(BlockPos.containing(entity.getEyePosition()))) {
            return true;
        }
        for (double up : entity.isCrouching() ? SQUATTING : STANDING) {
            Vec3 at = entity.position().add(0, up, 0);
            if (level.clip(new ClipContext(at, at.subtract(wind.scale(BEHIND)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity)).getType() != HitResult.Type.BLOCK) {
                return false;
            }
        }
        return true;
    }

    public static Vec3 push(Level level, Player player, Peak peak, long gameTime) {
        double strong = blows(gameTime) * peak.windy(player.position());
        Vec3 wind = peak.wind(gust(gameTime));
        if (strong == 0 || player.getAbilities().flying || player.isPassenger() || player.isSpectator() || sheltered(level, player, wind)) {
            return Vec3.ZERO;
        }
        return wind.scale(strong * (player.onGround() ? balance().pushesOnGround() : balance().pushesInAir()) * (player.isCrouching() ? balance().sneaking() : 1));
    }
}
