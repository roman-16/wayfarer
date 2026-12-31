package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.desert.Breath;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.desert.Hearing;
import io.github.roman16.wayfarer.desert.Inside;
import io.github.roman16.wayfarer.desert.SandWorm;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Trembling {
    private static final double FELT_BLOCKS = 56;
    private static final double HEARD_BLOCKS = 112;
    private static final double UNDER_BLOCKS = 14;
    private static final double WOUND_BLOCKS = 48;
    private static final float DEGREES = 0.9f;
    private static final float SETTLES = 0.06f;
    private static final int HEART_TICKS = 34;
    private static final int RUMBLE_TICKS = 50;
    private static float before;
    private static float now;
    private static int shaken;
    private static float strength;

    private Trembling() {}

    public static void shake(float strong, int ticks) {
        strength = strong;
        shaken = ticks;
    }

    private static Optional<SandWorm> worm(Minecraft minecraft) {
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof SandWorm worm) {
                return Optional.of(worm);
            }
        }
        return Optional.empty();
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.isPaused()) {
            return;
        }
        shaken = Math.max(0, shaken - 1);
        float wanted = shaken > 0 ? strength : 0;
        if (minecraft.level.dimension() == Inside.LEVEL) {
            belly(minecraft.level, player);
        } else if (minecraft.level.dimension() == Level.OVERWORLD) {
            wanted = Math.max(wanted, worm(minecraft).filter(worm -> !worm.sleeps()).map(worm -> ground(minecraft.level, player, worm)).orElse(0f));
        }
        before = now;
        now = Mth.approach(now, wanted, now < wanted ? SETTLES * 4 : SETTLES);
    }

    private static float ground(ClientLevel level, LocalPlayer player, SandWorm worm) {
        double away = worm.position().subtract(player.position()).horizontalDistance();
        boolean sand = !player.onGround() || player.getBlockStateOn().is(Hearing.GROUND);
        boolean moves = worm.position().subtract(worm.xo, worm.yo, worm.zo).horizontalDistance() > 0.3 || worm.lift() < -7.2 || worm.lift() > -6;
        if (worm.tickCount % RUMBLE_TICKS == 0 && away < HEARD_BLOCKS) {
            float loud = (float) ((1 - away / HEARD_BLOCKS) * (moves ? 7 : 3)) * (sand ? 1 : 0.4f);
            level.playLocalSound(worm.getX(), worm.getY(), worm.getZ(), Things.WORM_RUMBLES.get(), SoundSource.HOSTILE, loud, moves ? 1 : 0.8f, false);
        }
        if (moves && worm.lift() < 0 && level.random.nextInt(2) == 0) {
            BlockPos top = BlockPos.containing(worm.getX(), worm.getY() - 0.5, worm.getZ());
            BlockState ground = level.getBlockState(top);
            if (ground.is(Hearing.GROUND)) {
                for (int each = 0; each < 6; each++) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), worm.getX() + level.random.nextGaussian() * 3, worm.getY() + 1.8, worm.getZ() + level.random.nextGaussian() * 3, 0, 0.15, 0);
                }
            }
        }
        if (away > FELT_BLOCKS) {
            return 0;
        }
        float felt = (float) (1 - away / FELT_BLOCKS) * (moves ? 1.3f : 0.3f) + (away < UNDER_BLOCKS && moves ? 1.1f : 0);
        return sand ? felt : felt * 0.4f;
    }

    private static void belly(ClientLevel level, LocalPlayer player) {
        long time = level.getGameTime();
        double x = player.getX();
        double push = player.isCreative() || player.isSpectator() ? 0 : Breath.push(level, player);
        if (push != 0) {
            player.setDeltaMovement(player.getDeltaMovement().add(push, 0, 0));
        }
        Breath.Phase phase = Breath.phase(time, x);
        if (phase != Breath.phase(time - 1, x) && phase != Breath.Phase.REST) {
            boolean out = phase == Breath.Phase.OUT;
            level.playLocalSound(x + (out ? 8 : -8), player.getEyeY(), player.getZ(), (out ? Things.WORM_BREATHES_OUT : Things.WORM_BREATHES_IN).get(), SoundSource.AMBIENT, (float) (0.8 + x / Inside.LONG), 1, false);
        }
        if (phase != Breath.Phase.REST && time % 2 == 0) {
            double blows = (phase == Breath.Phase.OUT ? -1 : 0.5) * (0.3 + 0.5 * x / Inside.LONG) * Breath.swell(time, x);
            for (int each = 0; each < 3; each++) {
                level.addParticle(ParticleTypes.WHITE_ASH, x - Math.signum(blows) * 6 + level.random.nextGaussian() * 3, player.getEyeY() + level.random.nextGaussian() * 2, player.getZ() + level.random.nextGaussian() * 3, blows, 0, 0);
            }
        }
        double hurts = Inside.LONG - 11 - x;
        if (time % HEART_TICKS == 0) {
            level.playLocalSound(player.getX() + 6, player.getY(), player.getZ(), Things.WORM_HEART.get(), SoundSource.AMBIENT, (float) Mth.clampedLerp(1.4, 0.3, hurts / WOUND_BLOCKS), 1, false);
        }
    }

    @SubscribeEvent
    static void look(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        double scale = minecraft.options.screenEffectScale().get();
        double time = minecraft.level.getGameTime() % 24000 + event.getPartialTick();
        double felt = Mth.lerp(event.getPartialTick(), before, now) * DEGREES * scale;
        if (felt > 0.01) {
            event.setRoll(event.getRoll() + (float) (felt * (Math.sin(time * 1.9) + 0.6 * Math.sin(time * 3.1))));
            event.setPitch(event.getPitch() + (float) (felt * 0.5 * Math.sin(time * 2.6)));
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        Coast.know(Coast.Seen.NONE);
        Desert.know(Desert.Seen.NONE);
        before = 0;
        now = 0;
        shaken = 0;
    }
}
