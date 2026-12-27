package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Wayfarer;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
final class Menus {
    private static final List<String> FEEDBACK = List.of("menu.feedback", "menu.sendFeedback");
    private static final String INVMOVE = "invmove";
    private static final String JEI = "jei";
    private static final String MODS = "fml.menu.mods";
    private static final int PAUSE_GAP = 8;
    private static final int ROW = 24;
    private static final int TITLE_GAP = 4;

    private Menus() {}

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded(INVMOVE) && ModList.get().isLoaded(JEI)) {
            event.enqueueWork(InvMoveLink::register);
        }
    }

    @SubscribeEvent
    static void open(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof TitleScreen) {
            button(event, MODS).ifPresent(mods -> BugReport.beside(event, mods, TITLE_GAP));
        }
        if (event.getScreen() instanceof PauseScreen) {
            FEEDBACK.stream().map(key -> button(event, key)).flatMap(Optional::stream).findFirst().ifPresent(feedback -> dropRow(event, feedback.getY()));
            button(event, MODS).ifPresent(mods -> BugReport.beside(event, mods, PAUSE_GAP));
        }
    }

    private static void dropRow(ScreenEvent.Init.Post event, int row) {
        for (GuiEventListener listener : List.copyOf(event.getListenersList())) {
            if (listener instanceof AbstractWidget widget && widget.getY() == row) {
                event.removeListener(widget);
            } else if (listener instanceof AbstractWidget widget && widget.getY() > row) {
                widget.setY(widget.getY() - ROW);
            }
        }
    }

    private static Optional<Button> button(ScreenEvent.Init.Post event, String key) {
        return event.getListenersList().stream()
                .filter(listener -> listener instanceof Button button && button.getMessage().getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals(key))
                .map(Button.class::cast)
                .findFirst();
    }
}
