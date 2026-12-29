package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Wayfarer;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Tidy {
    private static final Deque<ChunkPos> grown = new ArrayDeque<>();

    private Tidy() {}

    public static void town(Town.Site site) {
        BoundingBox box = site.box();
        ChunkPos.rangeClosed(new ChunkPos(new BlockPos(box.minX(), 0, box.minZ())), new ChunkPos(new BlockPos(box.maxX(), 0, box.maxZ()))).forEach(grown::add);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        next(event.getServer().overworld());
    }

    static boolean next(ServerLevel level) {
        ChunkPos chunk = grown.poll();
        if (chunk == null) {
            return false;
        }
        Forest.of(level.getServer()).site().filter(site -> level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null).ifPresent(site -> {
            BoundingBox box = site.box();
            BoundingBox clip = new BoundingBox(chunk.getMinBlockX(), box.minY(), chunk.getMinBlockZ(), chunk.getMaxBlockX(), box.maxY(), chunk.getMaxBlockZ());
            Streets.paint(new Brush(level, clip, site));
        });
        return true;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        grown.clear();
    }
}
