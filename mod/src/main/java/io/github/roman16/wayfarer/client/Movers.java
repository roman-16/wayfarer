package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.gift.Motions;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import io.github.roman16.wayfarer.gift.Sliding;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Movers {
    private static final int SOUND_TICKS = 5;
    private static final Map<Motion, Set<Integer>> others = new EnumMap<>(Motion.class);

    private Movers() {}

    public static void show(Motions.Shown shown) {
        Set<Integer> movers = others.computeIfAbsent(shown.motion(), motion -> new HashSet<>());
        if (shown.now()) {
            movers.add(shown.player());
        } else {
            movers.remove(shown.player());
        }
    }

    public static boolean does(Player player, Motion motion) {
        if (player == Minecraft.getInstance().player) {
            return motion == Motion.GLIDES ? Gliders.glides() : Sliders.slides();
        }
        return others.getOrDefault(motion, Set.of()).contains(player.getId());
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.isPaused()) {
            return;
        }
        for (Player player : minecraft.level.players()) {
            if (does(player, Motion.SLIDES) && player.onGround()) {
                sprays(player);
            }
        }
    }

    private static void sprays(Player player) {
        BlockState under = Sliding.under(player);
        double fast = player.position().subtract(player.xo, player.yo, player.zo).horizontalDistance();
        boolean icy = Sliding.icy(under);
        for (int each = 0; each < fast * 8; each++) {
            double across = (player.getRandom().nextDouble() - 0.5) * 0.9;
            player.level().addParticle(icy ? ParticleTypes.SNOWFLAKE : new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), player.getX() + across, player.getY() + 0.1, player.getZ() - across, across * 0.3, 0.12, -across * 0.3);
        }
        if (player.tickCount % SOUND_TICKS == 0) {
            player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), Things.SLIDES.get(), SoundSource.PLAYERS, (float) Math.min(1, 0.2 + fast * 0.7), (float) ((icy ? 1.2 : 0.8) + fast * 0.4), false);
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        others.clear();
    }
}
