package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.desert.Inside;
import io.github.roman16.wayfarer.mountain.Library;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Town;
import io.github.roman16.wayfarer.trip.Meadow;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Silence {
    private static final float FAINTEST = 0.0001f;
    private static final float MUTE = -80;
    private static final int DECIBELS = 20;
    private static final List<String> PEOPLE = List.of("villager", "wandering_trader");
    private static final String AMBIENCE = "ambientsounds";
    private static boolean changing;
    private static float heard = 1;

    private Silence() {}

    private static boolean nature(SoundInstance sound) {
        ResourceLocation id = sound.getLocation();
        if (id.getNamespace().equals(Wayfarer.MODID)) {
            return false;
        }
        return switch (sound.getSource()) {
            case AMBIENT, MUSIC -> true;
            case NEUTRAL -> id.getPath().contains("ambient") && PEOPLE.stream().noneMatch(id.getPath()::contains);
            default -> id.getNamespace().equals(AMBIENCE);
        };
    }

    public static float of(SoundInstance sound) {
        if (heard == 1 || !nature(sound)) {
            return 1;
        }
        return sound.isLooping() ? Math.max(heard, FAINTEST) : heard;
    }

    public static boolean changing() {
        return changing;
    }

    public static float quieter(float decibels) {
        return heard == 1 ? decibels : Math.max(MUTE, decibels + DECIBELS * (float) Math.log10(Math.max(heard, FAINTEST)));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean silent = minecraft.player != null && minecraft.level != null
                && (minecraft.level.dimension() == Inside.LEVEL || minecraft.level.dimension() == Level.OVERWORLD && (Town.silent(Forest.known(), minecraft.player.blockPosition()) || Meadow.silent(minecraft.player.blockPosition()) || Library.quiet(minecraft.player.blockPosition())));
        float before = heard;
        heard = Mth.approach(heard, silent ? 0 : 1, 1f / Balance.get().town().silenceTicks());
        changing = before != heard;
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        Forest.know(Forest.Seen.NONE);
        Meadow.know(Optional.empty());
        heard = 1;
    }
}
