package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Wayfarer;
import java.util.function.BooleanSupplier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Darkness {
    private static final int BLACK = 0xFF000000;
    private static final int BLINKS_TICKS = 4;
    private static final int HOLDS_TICKS = 24;
    private static final int LIFTS_TICKS = 30;
    private static final int LONGEST_TICKS = 160;
    private static boolean elsewhere;
    private static ResourceKey<Level> from;
    private static int falls;
    private static int held;
    private static int lifts;
    private static int passed;

    private Darkness() {}

    public static boolean fallen() {
        return falls > 0;
    }

    public static void fall(int ticks, boolean away) {
        Minecraft minecraft = Minecraft.getInstance();
        elsewhere = away;
        from = minecraft.level == null ? null : minecraft.level.dimension();
        falls = ticks;
        held = 0;
        lifts = 0;
        passed = 0;
    }

    private static int lifting() {
        return elsewhere ? LIFTS_TICKS : BLINKS_TICKS * 2;
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (falls == 0) {
            return;
        }
        passed++;
        boolean arrived = minecraft.level != null && (elsewhere ? minecraft.level.dimension() != from : passed >= falls) && minecraft.screen == null;
        held += arrived ? 1 : 0;
        if (held > (elsewhere ? HOLDS_TICKS : 0) || passed > LONGEST_TICKS) {
            lifts++;
        }
        if (lifts > lifting()) {
            falls = 0;
        }
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        if (falls == 0) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(true);
        float dark = lifts > 0 ? 1 - (lifts + partial) / lifting() : (passed + partial) / falls;
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (int) (Mth.clamp(dark, 0, 1) * 255) << 24);
    }

    static final class Passage extends ReceivingLevelScreen {
        Passage(BooleanSupplier received, Reason reason) {
            super(received, reason);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
            graphics.fill(0, 0, width, height, BLACK);
        }

        @Override
        public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
            graphics.fill(0, 0, width, height, BLACK);
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        falls = 0;
    }
}
