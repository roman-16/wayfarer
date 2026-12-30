package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Song {
    private static final int HEARD_BLOCKS = 48;
    private static final int NOTE_TICKS = 9;
    private static final int PAUSE_TICKS = 24;
    private static final int[][] TUNE = {{0, 3, 5, 7, 5, 3}, {5, 7, 10, 7, 5, 3}, {0, 3, 5, 3, 0, -2}, {-2, 0, 3, 0, -2, -5}};
    private static final int[][] LULLABY = {{7, 5, 3, 5, 3, 0}, {3, 5, 3, 0, -2, 0}, {7, 5, 3, 0, 3, -2}, {-2, 0, -5, -5}};
    private static final int TWELVE = 12;
    private static final List<Note> coming = new ArrayList<>();

    private Song() {}

    private record Note(ServerLevel level, BlockPos at, float pitch, boolean high, int tick) {}

    static boolean sung() {
        return coming.isEmpty();
    }

    static int sing(ServerLevel level, BlockPos at, int verse, boolean lullaby) {
        int[] notes = (lullaby ? LULLABY : TUNE)[verse % TUNE.length];
        int start = level.getServer().getTickCount() + 1;
        for (int each = 0; each < notes.length; each++) {
            float pitch = (float) Math.pow(2, notes[each] / (double) TWELVE);
            coming.add(new Note(level, at, lullaby ? pitch * 0.94f : pitch, true, start + each * NOTE_TICKS));
            if (each % 3 == 0 && !lullaby) {
                coming.add(new Note(level, at, pitch, false, start + each * NOTE_TICKS));
            }
        }
        return notes.length * NOTE_TICKS + PAUSE_TICKS;
    }

    static boolean anyoneNear(ServerLevel level, BlockPos at) {
        return level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), HEARD_BLOCKS, false) != null;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        coming.removeIf(note -> {
            if (note.tick() > now) {
                return false;
            }
            note.level().playSound(null, note.at(), note.high() ? Things.SINGERS_HIGH.get() : Things.SINGERS_LOW.get(), SoundSource.NEUTRAL, 2.5f, note.pitch());
            return true;
        });
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        coming.clear();
    }
}
