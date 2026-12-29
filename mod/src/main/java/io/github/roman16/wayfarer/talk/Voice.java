package io.github.roman16.wayfarer.talk;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum Voice {
    DESERTER(0x9FC3D9),
    NARRATOR(0xC6C6C6),
    RIDER(0xE0705A),
    STRANGER(0xE8C170);

    private final int colour;

    Voice(int colour) {
        this.colour = colour;
    }

    int colour() {
        return colour;
    }

    Component named() {
        return this == NARRATOR ? Component.empty() : Component.translatable("voice.wayfarer." + name().toLowerCase(Locale.ROOT));
    }
}
