package io.github.roman16.wayfarer.talk;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum Voice {
    BARD(0xE0B84F),
    DESERTER(0x9FC3D9),
    DRUMMER(0xC9A27A),
    FATHER(0x7FB7BE),
    GIRL(0xA6D8E8),
    KNIGHT_PLAYER(0xB8BCC8),
    LEADING_LADY(0xE58FB0),
    NARRATOR(0xC6C6C6),
    OLD_SINGER(0xE3C9A0),
    OLD_WOMAN(0xD8A7B1),
    RAVEN(0x8F86B8),
    RIDER(0xE0705A),
    SICK_PLAYER(0xA9C48A),
    SINGER(0xD99A6C),
    STRANGER(0xE8C170),
    WAYFARER(0x8FD0A8);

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
