package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talks;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Subtitles {
    private static final float SHADE = 0.6f;
    private static final int ABOVE_HOTBAR = 74;
    private static final int ANSWER_GAP = 4;
    private static final int ANSWER_LEFT = 16;
    private static final int ANSWER_WIDTH = 180;
    private static final int LINE = 10;
    private static final int LINGER_TICKS = 30;
    private static final int NUMBER = 0xFFD75E;
    private static final int PAD = 4;
    private static final int WHITE = 0xFFFFFF;
    private static final int WIDTH = 300;
    private static List<Component> answers = List.of();
    private static Talks.Heard heard;
    private static int age;
    private static int asked;

    private Subtitles() {}

    public static void hear(Talks.Heard line) {
        heard = line;
        age = 0;
    }

    public static void offer(List<Component> offered) {
        answers = offered;
        asked = 0;
    }

    public static List<String> shown() {
        return heard == null ? List.of() : List.of(heard.by().getString(), heard.text().getString());
    }

    public static List<String> choices() {
        return answers.stream().map(Component::getString).toList();
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) {
            return;
        }
        age++;
        asked++;
        if (heard != null && answers.isEmpty() && age > heard.ticks() + LINGER_TICKS) {
            heard = null;
        }
        if (answers.isEmpty() || minecraft.screen != null) {
            return;
        }
        KeyMapping[] slots = minecraft.options.keyHotbarSlots;
        for (int index = 0; index < Math.min(answers.size(), slots.length); index++) {
            boolean pressed = false;
            while (slots[index].consumeClick()) {
                pressed = true;
            }
            if (pressed && asked > Balance.get().talk().answerLockTicks()) {
                PacketDistributor.sendToServer(new Talks.Pick(index));
                answers = List.of();
                return;
            }
        }
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.player == null) {
            return;
        }
        line(graphics, minecraft);
        choices(graphics, minecraft);
    }

    private static void line(GuiGraphics graphics, Minecraft minecraft) {
        if (heard == null) {
            return;
        }
        Font font = minecraft.font;
        boolean named = !heard.by().getString().isEmpty();
        Component text = named ? Component.empty().append(heard.by().copy().withColor(heard.colour())).append("  ").append(heard.text()) : heard.text().copy().withColor(heard.colour());
        List<FormattedCharSequence> rows = font.split(text, Math.min(WIDTH, graphics.guiWidth() - PAD * 8));
        int widest = rows.stream().mapToInt(font::width).max().orElse(0);
        int left = (graphics.guiWidth() - widest) / 2;
        int top = graphics.guiHeight() - ABOVE_HOTBAR - rows.size() * LINE;
        graphics.fill(left - PAD, top - PAD, left + widest + PAD, top + rows.size() * LINE + PAD - 2, minecraft.options.getBackgroundColor(SHADE));
        for (FormattedCharSequence row : rows) {
            graphics.drawString(font, row, left, top, WHITE);
            top += LINE;
        }
    }

    private static void choices(GuiGraphics graphics, Minecraft minecraft) {
        if (answers.isEmpty()) {
            return;
        }
        Font font = minecraft.font;
        int left = graphics.guiWidth() / 2 + ANSWER_LEFT;
        int room = Math.min(ANSWER_WIDTH, graphics.guiWidth() - left - PAD * 6);
        int top = graphics.guiHeight() / 2 - answers.size() * (LINE + ANSWER_GAP + PAD) / 2;
        for (int index = 0; index < answers.size(); index++) {
            Component key = minecraft.options.keyHotbarSlots[index].getTranslatedKeyMessage().copy().withColor(NUMBER);
            int indent = font.width(key) + PAD * 2;
            List<FormattedCharSequence> rows = font.split(answers.get(index), room - indent);
            int widest = rows.stream().mapToInt(font::width).max().orElse(0);
            graphics.fill(left - PAD, top - PAD + 1, left + indent + widest + PAD, top + rows.size() * LINE + 1, minecraft.options.getBackgroundColor(SHADE));
            graphics.drawString(font, key, left, top, WHITE);
            for (FormattedCharSequence row : rows) {
                graphics.drawString(font, row, left + indent, top, WHITE);
                top += LINE;
            }
            top += ANSWER_GAP;
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        heard = null;
        answers = List.of();
    }
}
