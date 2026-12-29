package io.github.roman16.wayfarer.town;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public final class Drafts {
    private Drafts() {}

    public static Forest load(CompoundTag tag, HolderLookup.Provider registries) {
        return Forest.load(tag, registries);
    }

    public static void forget() {
        Escape.stopped(null);
        Lamps.stopped(null);
        Tidy.stopped(null);
    }

    public static void rest(int ticks) {
        Escape.rest(ticks);
    }

    public static void town(ServerLevel level, Town.Site site) {
        Streets.paint(new Brush(level, site.box(), site));
    }

    public static void tidy(ServerLevel level) {
        boolean more = true;
        while (more) {
            more = Tidy.next(level);
        }
    }
}
