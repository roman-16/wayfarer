package io.github.roman16.wayfarer.trip;

import com.mojang.logging.LogUtils;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.slf4j.Logger;

public final class Masons {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_masons", Comparator.comparingLong(ChunkPos::toLong), 200);
    private static final int BLOCKS_A_TICK = 2048;
    private static final int CHUNK = 16;
    private static final int COMES_BLOCKS = 256;
    private static final int EVERY_TICKS = 10;

    private Work now;
    private Sketch sketch;

    public record Work(String name, BlockPos middle, int reach, Function<ServerLevel, Sketch> plan, Consumer<ServerLevel> stands) {}

    public static void hold(ServerLevel level, BlockPos middle, int reach) {
        ChunkPos chunk = new ChunkPos(middle);
        level.getChunkSource().addRegionTicket(TICKET, chunk, reach / CHUNK + 2, chunk);
    }

    public boolean works() {
        return sketch != null;
    }

    public static boolean near(ServerLevel level, BlockPos middle, int reach) {
        int comes = level.getServer().getPlayerList().getViewDistance() * CHUNK + COMES_BLOCKS;
        return level.players().stream().anyMatch(player -> Math.hypot(player.getX() - middle.getX(), player.getZ() - middle.getZ()) < comes) && Land.loaded(level, middle, reach);
    }

    public void tick(ServerLevel level, List<Work> waiting) {
        MinecraftServer server = level.getServer();
        boolean looks = server.getTickCount() % EVERY_TICKS == 0;
        if (sketch == null) {
            if (looks) {
                next(level, waiting).ifPresent(work -> {
                    hold(level, work.middle(), work.reach());
                    if (Land.loaded(level, work.middle(), work.reach())) {
                        begin(level, work);
                    }
                });
            }
            return;
        }
        if (looks) {
            hold(level, now.middle(), now.reach());
        }
        raise(level, BLOCKS_A_TICK);
    }

    private static Optional<Work> next(ServerLevel level, List<Work> waiting) {
        int comes = level.getServer().getPlayerList().getViewDistance() * CHUNK + COMES_BLOCKS;
        record Asked(Work work, double away) {}
        return waiting.stream().map(work -> new Asked(work, level.players().stream().mapToDouble(player -> Math.hypot(player.getX() - work.middle().getX(), player.getZ() - work.middle().getZ())).min().orElse(Double.MAX_VALUE)))
                .filter(asked -> asked.away() < comes).min(Comparator.comparingDouble(Asked::away)).map(Asked::work);
    }

    public void begin(ServerLevel level, Work work) {
        long started = System.nanoTime();
        now = work;
        sketch = work.plan().apply(level);
        LOGGER.info("the {} goes up at {}, {} blocks, planned in {} ms", work.name(), work.middle().toShortString(), sketch.blocks().size(), (System.nanoTime() - started) / 1_000_000);
    }

    public void raise(ServerLevel level, int most) {
        if (sketch.raise(level, most)) {
            Work done = now;
            forget();
            done.stands().accept(level);
            LOGGER.info("the {} stands", done.name());
        }
    }

    public void forget() {
        now = null;
        sketch = null;
    }
}
