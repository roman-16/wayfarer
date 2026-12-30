package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Balance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Breath {
    private static final double CARRIES = 0.03;
    private static final double SHELTER = 3.2;
    private static final int[] DEEP = {100, 30, 90, 20};
    private static final int[] RESTLESS = {64, 16, 64, 16};

    private Breath() {}

    public enum Phase {
        IN,
        OUT,
        REST
    }

    private static int[] rhythm(double x) {
        return x < Inside.LAKE_FROM ? DEEP : RESTLESS;
    }

    private static int moment(long time, int[] rhythm) {
        return (int) Math.floorMod(time, (long) rhythm[0] + rhythm[1] + rhythm[2] + rhythm[3]);
    }

    public static Phase phase(long time, double x) {
        int[] rhythm = rhythm(x);
        int now = moment(time, rhythm);
        return now < rhythm[0] ? Phase.OUT : now < rhythm[0] + rhythm[1] ? Phase.REST : now < rhythm[0] + rhythm[1] + rhythm[2] ? Phase.IN : Phase.REST;
    }

    public static float swell(long time, double x) {
        int[] rhythm = rhythm(x);
        int now = moment(time, rhythm);
        int since = now < rhythm[0] ? now : now - rhythm[0] - rhythm[1];
        int lasts = now < rhythm[0] ? rhythm[0] : rhythm[2];
        return phase(time, x) == Phase.REST ? 0 : (float) Math.sin(Math.PI * Math.min(1, (since + 1) / (double) lasts));
    }

    private static boolean calm(double x) {
        return x > Inside.MOUTH_TO && x < Inside.CALM_TO || x > Inside.WAGON_FROM && x < Inside.WAGON_TO;
    }

    public static double push(Level level, Entity entity) {
        double x = entity.getX();
        if (calm(x) || x < 0 || x > Inside.LONG) {
            return 0;
        }
        Balance.Worm balance = Balance.get().worm();
        double swell = Math.min(1, swell(level.getGameTime(), x) * 1.6);
        return switch (phase(level.getGameTime(), x)) {
            case IN -> x < Inside.CALM_TO ? 0 : CARRIES * swell;
            case OUT -> sheltered(level, entity) ? 0 : -swell * Mth.lerp(x / Inside.LONG, balance.breathLeast(), balance.breathMost());
            case REST -> 0;
        };
    }

    public static boolean sheltered(Level level, Entity entity) {
        Vec3 waist = entity.position().add(0, entity.getBbHeight() * 0.6, 0);
        return level.clip(new ClipContext(waist, waist.add(SHELTER, 0, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity)).getType() == HitResult.Type.BLOCK;
    }
}
