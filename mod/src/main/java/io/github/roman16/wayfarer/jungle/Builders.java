package io.github.roman16.wayfarer.jungle;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Builders {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_jungle", Comparator.comparingLong(ChunkPos::toLong), 200);
    private static final int BLOCKS_A_TICK = 2048;
    private static final int CHUNK = 16;
    private static final int COMES_BLOCKS = 256;
    private static final int EVERY_TICKS = 10;
    private static final int REACH = 80;
    private static final int TREES = 64;

    private static Sketch sketch;

    private Builders() {}

    static void hold(ServerLevel level, Grounds grounds) {
        ChunkPos chunk = new ChunkPos(grounds.base());
        level.getChunkSource().addRegionTicket(TICKET, chunk, REACH / CHUNK + 2, chunk);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Jungle jungle = Jungle.of(server);
        if (jungle.made() || jungle.grounds().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Grounds grounds = jungle.grounds().get();
        if (sketch == null) {
            int comes = server.getPlayerList().getViewDistance() * CHUNK + COMES_BLOCKS;
            if (server.getTickCount() % EVERY_TICKS != 0 || level.getPlayers(player -> grounds.near(player.blockPosition(), comes)).isEmpty()) {
                return;
            }
            hold(level, grounds);
            if (Land.loaded(level, grounds.base(), REACH)) {
                begin(level, grounds);
            }
            return;
        }
        if (server.getTickCount() % EVERY_TICKS == 0) {
            hold(level, grounds);
        }
        raise(level, jungle, grounds, BLOCKS_A_TICK);
    }

    static void begin(ServerLevel level, Grounds grounds) {
        long started = System.nanoTime();
        sketch = Temple.plan(level, grounds);
        LOGGER.info("the temple goes up at {}, {} blocks, planned in {} ms", grounds.base().toShortString(), sketch.blocks().size(), (System.nanoTime() - started) / 1_000_000);
    }

    static void raise(ServerLevel level, Jungle jungle, Grounds grounds, int most) {
        if (!sketch.raise(level, most)) {
            return;
        }
        Works.prune(level, BoundingBox.fromCorners(grounds.base().offset(CHUNK - REACH, 0, CHUNK - REACH), grounds.base().offset(REACH - CHUNK, TREES, REACH - CHUNK)));
        sketch = null;
        jungle.make();
        jungle.show(level.getServer());
        LOGGER.info("the temple stands");
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        sketch = null;
    }
}
