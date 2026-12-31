package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.jungle.Jungle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class FestivalNight {
    private static final float TURNS = 1 / 60f;
    private static final int DUSK_BLOCKS = 24;
    private static final int MIDNIGHT = 18000;
    private static boolean outside;
    private static float fallen;

    private FestivalNight() {}

    public static long time(long real) {
        if (fallen == 0 || outside) {
            return real;
        }
        long today = Math.floorMod(real, (long) Level.TICKS_PER_DAY);
        long goes = Math.floorMod(MIDNIGHT - today + Level.TICKS_PER_DAY / 2, (long) Level.TICKS_PER_DAY) - Level.TICKS_PER_DAY / 2;
        return real + Math.round(goes * Mth.smoothstep(fallen));
    }

    public static void stepOutside(boolean steps) {
        outside = steps;
    }

    static long outside(ClientLevel level) {
        stepOutside(true);
        long real = level.getDayTime();
        stepOutside(false);
        return real;
    }

    private static float wanted(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.level == null || minecraft.level.dimension() != Level.OVERWORLD) {
            return 0;
        }
        int night = Balance.get().temple().nightBlocks();
        return Jungle.known().festival().map(grounds -> (float) Mth.clamp((night + DUSK_BLOCKS - grounds.away(minecraft.player.position())) / DUSK_BLOCKS, 0, 1)).orElse(0f);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        fallen = Mth.approach(fallen, wanted(Minecraft.getInstance()), TURNS);
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        Jungle.know(Jungle.Seen.NONE);
        fallen = 0;
    }
}
