package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.jungle.Crowd;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class CrowdMood {
    private static final int EASES_TICKS = 8;
    private static Crowd.Mood mood = Crowd.Mood.CALM;
    private static int left;

    private CrowdMood() {}

    public static void feel(Crowd.Mood now, int ticks) {
        mood = now;
        left = ticks;
    }

    static Crowd.Mood mood() {
        return left > 0 ? mood : Crowd.Mood.CALM;
    }

    static float strength() {
        return Math.min(1, left / (float) EASES_TICKS);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        left = Math.max(0, left - 1);
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        left = 0;
    }
}
