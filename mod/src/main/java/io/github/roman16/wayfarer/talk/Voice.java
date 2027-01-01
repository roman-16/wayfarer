package io.github.roman16.wayfarer.talk;

import io.github.roman16.wayfarer.dragon.Truth;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

public enum Voice {
    ARCHER(0xA9C07A),
    BARD(0xE0B84F),
    BELL_RINGER(0xD96A5E),
    BOATBUILDER(0xC49A6C),
    CANVAS_MAN(0xCDBE9A),
    CAPTAIN(0xD98F7A),
    CARPENTER(0xC98F5A),
    CHILD(0xF2D16B),
    COOK(0xE09A8A),
    COUNTING_MAN(0xC2B8D8),
    DESERTER(0x9FC3D9),
    DRAGON(0xFF8A5C),
    DRUMMER(0xC9A27A),
    ELDEST(0xE0B08C),
    ELDER_SISTER(0xA9B4C4),
    EMBROIDERER(0xE59A86),
    FATHER(0x7FB7BE),
    FISHERMAN(0x7DB0D8),
    FISHERWOMAN(0xC7A5F0),
    FLAG_CHILD(0x86B4E0),
    FLOUR_WOMAN(0xE6DCC0),
    FROG(0x9CCB5E),
    GARDENER(0x9DB87A),
    GIRL(0xA6D8E8),
    KNIGHT_PLAYER(0xB8BCC8),
    LEADING_LADY(0xE58FB0),
    LIBRARIAN(0xF0A860),
    MAYOR(0xE8B65A),
    MEASURER(0xC9C2B0),
    MERCHANT(0xC9A06A),
    MIDDLE_ONE(0xB9D08A),
    NARRATOR(0xC6C6C6),
    NEIGHBOUR(0xB8C79A),
    NET_MENDER(0x9BCBB0),
    NOTE(0xB9B2A2),
    OLDER_TWIN(0xE58A7A),
    OLD_FRIEND(0xB7C4A2),
    OLD_SINGER(0xE3C9A0),
    OLD_SLOTH(0xD6C08F),
    OLD_WOMAN(0xD8A7B1),
    QUILT_WOMAN(0xC4A0D0),
    RAVEN(0x8F86B8),
    RIDER(0xE0705A),
    ROPE_CHILD(0xF0B45A),
    SEAMSTRESS(0xF09A90),
    SEEKER(0x9ED3E6),
    SICK_PLAYER(0xA9C48A),
    SINGER(0xD99A6C),
    SNOW_BOY(0x8FC0A0),
    SNOW_GIRL(0xF0C077),
    SOUP_WOMAN(0xD9A9C4),
    STRANGER(0xE8C170),
    WATCHER(0xE8A24F),
    WAYFARER(0x8FD0A8),
    WOODCUTTER(0xC2A98A),
    YOUNGER_SISTER(0xE07F6E),
    YOUNGER_TWIN(0x86A6E8),
    YOUNGEST(0xF2C6D4);

    private final int colour;

    Voice(int colour) {
        this.colour = colour;
    }

    int colour() {
        return colour;
    }

    Component named(MinecraftServer server) {
        return switch (this) {
            case DRAGON -> Truth.of(server).name();
            case NARRATOR -> Component.empty();
            default -> Component.translatable("voice.wayfarer." + name().toLowerCase(Locale.ROOT));
        };
    }
}
