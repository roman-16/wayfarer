package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.end.Epilogue;
import java.util.List;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class PagesScreen extends Screen {
    private static final Component ON = Component.translatable("page.wayfarer.on");
    private static final Component ON_OR_OUT = Component.translatable("page.wayfarer.on_or_out");
    private static final int BLACK = 0xFF000000;
    private static final int FADES_TICKS = 16;
    private static final int GREY = 0x8C8C8C;
    private static final int HINTS_TICKS = 50;
    private static final int LINE = 14;
    private static final int LOCKED_TICKS = 8;
    private static final int WHITE = 0xF2F0E8;
    private static final int WIDTH = 280;
    private final List<Component> pages;
    private final Runnable read;
    private final boolean skips;
    private int age;
    private int page;

    private PagesScreen(List<Component> pages, boolean skips, Runnable read) {
        super(GameNarrator.NO_TITLE);
        this.pages = pages;
        this.read = read;
        this.skips = skips;
    }

    public static void ends(List<Component> pages) {
        Minecraft.getInstance().setScreen(new PagesScreen(pages, false, () -> PacketDistributor.sendToServer(new Epilogue.Read())));
    }

    public static void recaps(List<Component> pages) {
        Minecraft.getInstance().setScreen(new PagesScreen(pages, true, () -> {}));
    }

    @Override
    public void tick() {
        age++;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return skips;
    }

    @Override
    public Component getNarrationMessage() {
        return pages.get(Math.min(page, pages.size() - 1));
    }

    private void next() {
        if (age < LOCKED_TICKS) {
            return;
        }
        if (age < FADES_TICKS) {
            age = FADES_TICKS;
            return;
        }
        age = 0;
        page++;
        if (page >= pages.size()) {
            read.run();
            onClose();
        } else {
            triggerImmediateNarration(true);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && !skips || key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_RIGHT) {
            next();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        next();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        graphics.fill(0, 0, width, height, BLACK);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics, mouseX, mouseY, partial);
        if (page >= pages.size()) {
            return;
        }
        List<FormattedCharSequence> rows = rows(pages.get(page), Math.min(WIDTH, width - LINE * 4));
        int top = height / 2 - rows.size() * LINE / 2;
        for (FormattedCharSequence row : rows) {
            fading(graphics, row, top, WHITE, (age + partial) / FADES_TICKS);
            top += LINE;
        }
        fading(graphics, (skips ? ON_OR_OUT : ON).getVisualOrderText(), height - LINE * 3, GREY, (age + partial - HINTS_TICKS) / FADES_TICKS);
    }

    private List<FormattedCharSequence> rows(Component text, int widest) {
        int fewest = font.split(text, widest).size();
        int narrow = widest;
        while (fewest > 1 && narrow > widest / 2 && font.split(text, narrow - 1).size() == fewest) {
            narrow--;
        }
        return font.split(text, narrow);
    }

    private void fading(GuiGraphics graphics, FormattedCharSequence text, int top, int colour, float shown) {
        int alpha = (int) (Mth.clamp(shown, 0, 1) * 255);
        if (alpha > 4) {
            graphics.drawString(font, text, (width - font.width(text)) / 2, top, alpha << 24 | colour, false);
        }
    }
}
