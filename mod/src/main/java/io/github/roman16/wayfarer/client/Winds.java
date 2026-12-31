package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.mountain.Gusts;
import io.github.roman16.wayfarer.mountain.Library;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.mountain.Peak;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
final class Winds {
    private static final double FAST = 1.5;
    private static final double SLOW = 0.35;
    private static final int AROUND = 12;
    private static final int GUSTING = 14;
    private static final int RISING = 3;
    private static boolean flutters;
    private static boolean gusts;

    private Winds() {}

    static Vec3 towards(Level level, BlockPos at) {
        return Mountains.known().peak().filter(peak -> peak.windy(Vec3.atCenterOf(at)) > 0).map(peak -> peak.wind(Gusts.gust(level.getGameTime()))).orElse(new Vec3(1, 0, 0));
    }

    static double strength(Level level, float partial) {
        double now = level.getGameTime() + partial;
        return Mountains.known().peak().isEmpty() ? 0 : Math.max(Gusts.flutter(now) * 0.8, Gusts.blows(now));
    }

    @SubscribeEvent
    static void push(MovementInputUpdateEvent event) {
        if (event.getEntity() instanceof LocalPlayer player && player == Minecraft.getInstance().player && player.level().dimension() == Level.OVERWORLD) {
            Mountains.known().peak().ifPresent(peak -> {
                Vec3 push = Gusts.push(player.level(), player, peak, player.level().getGameTime());
                if (push != Vec3.ZERO) {
                    player.setDeltaMovement(player.getDeltaMovement().add(push));
                }
            });
        }
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Optional<Peak> here = minecraft.level == null || minecraft.player == null || minecraft.isPaused() || minecraft.level.dimension() != Level.OVERWORLD ? Optional.empty() : Mountains.known().peak();
        if (here.isEmpty() || here.get().windy(minecraft.player.position()) == 0 || Library.quiet(minecraft.player.blockPosition())) {
            flutters = false;
            gusts = false;
            return;
        }
        ClientLevel level = minecraft.level;
        double strong = here.get().windy(minecraft.player.position());
        double flutter = Gusts.flutter(level.getGameTime()) * strong;
        double blows = Gusts.blows(level.getGameTime()) * strong;
        Vec3 wind = here.get().wind(Gusts.gust(level.getGameTime()));
        boolean inside = !level.canSeeSky(minecraft.player.blockPosition().above());
        Vec3 from = minecraft.player.getEyePosition().subtract(wind.scale(AROUND / 2.0));
        if (flutter > 0 && !flutters) {
            level.playLocalSound(from.x, from.y, from.z, Things.WIND_RISES.get(), SoundSource.WEATHER, inside ? 0.25f : (float) strong, 1, false);
        }
        if (blows > 0 && !gusts) {
            level.playLocalSound(from.x, from.y, from.z, Things.WIND_BLOWS.get(), SoundSource.WEATHER, inside ? 0.35f : (float) strong * 1.4f, 0.9f + level.random.nextFloat() * 0.2f, false);
        }
        flutters = flutter > 0;
        gusts = blows > 0;
        int count = inside ? 0 : (int) Math.round(blows > 0 ? blows * GUSTING : flutter * RISING);
        for (int each = 0; each < count; each++) {
            Vec3 at = minecraft.player.position().add(wind.scale(-AROUND * level.random.nextDouble())).add((level.random.nextDouble() - 0.5) * AROUND * 2, level.random.nextDouble() * AROUND / 2 - 1, (level.random.nextDouble() - 0.5) * AROUND * 2);
            Vec3 speed = wind.scale(blows > 0 ? FAST : SLOW);
            level.addParticle(each % 2 == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.CLOUD, at.x, at.y, at.z, speed.x, blows > 0 ? 0.02 : 0, speed.z);
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        Mountains.know(Mountains.Seen.NONE);
    }
}
