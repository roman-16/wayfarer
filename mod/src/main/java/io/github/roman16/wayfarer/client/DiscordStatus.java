package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.HudState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLEnvironment;

public final class DiscordStatus {
    private static final String CAMP = "https://raw.githubusercontent.com/roman-16/wayfarer/main/mod/src/main/resources/assets/minecraft/textures/gui/title/background/dusk/panorama_0.png";
    private static final int TICKS_A_SECOND = 20;
    private static int ticks;

    private DiscordStatus() {}

    static void tick(Minecraft minecraft) {
        if (FMLEnvironment.production && ticks++ % TICKS_A_SECOND == 0) {
            Discord.show(status(minecraft));
        }
    }

    public static String line(Minecraft minecraft) {
        return status(minecraft).line();
    }

    private static Discord.Status status(Minecraft minecraft) {
        String pack = Component.translatable("wayfarer.discord.pack").getString();
        ClientPacketListener connection = minecraft.getConnection();
        if (minecraft.level == null || connection == null) {
            return new Discord.Status(pack, Component.translatable("wayfarer.discord.title_screen").getString(), CAMP, pack);
        }
        int team = connection.getOnlinePlayers().size();
        Component company = team > 1 ? Component.translatable("wayfarer.discord.team", team) : Component.translatable("wayfarer.discord.alone");
        return new Discord.Status(act(HudState.act).getString(), company.getString(), CAMP, pack);
    }

    private static Component act(String act) {
        if (act.isEmpty()) {
            return Component.translatable("wayfarer.discord.pack");
        }
        if (act.chars().allMatch(Character::isDigit)) {
            return Component.translatable("wayfarer.discord.act", act);
        }
        return Component.translatable("wayfarer.discord." + act);
    }
}
