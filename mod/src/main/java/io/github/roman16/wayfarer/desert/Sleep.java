package io.github.roman16.wayfarer.desert;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Land;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Sleep {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_sleep", Comparator.comparingLong(ChunkPos::toLong), 200);
    private static final int BREATH_TICKS = 120;
    private static final int BODY_STEP = 8;
    private static final int HELD_CHUNKS = 2;
    private static final int LOADED_BLOCKS = 16;
    private static final int LOOK_BLOCKS = 96;
    private static final int LOOK_STEP = 24;
    private static final int MOVED_BLOCKS = 256;
    private static final int PUFF_TICKS = 24;
    private static final int ROCK_BLOCKS = 12;
    private static final int WAYS = 8;
    private static Vec3 lookedFrom = Vec3.ZERO;
    private static CompletableFuture<Spot> looking;

    private Sleep() {}

    private record Spot(int x, int z, float yaw, double worth) {}

    static void look(ServerLevel level, Desert desert) {
        if (looking == null || lookedFrom.distanceToSqr(desert.x(), 0, desert.z()) > MOVED_BLOCKS * MOVED_BLOCKS) {
            lookedFrom = new Vec3(desert.x(), 0, desert.z());
            Land land = new Land(level);
            BlockPos middle = desert.middle().orElseThrow();
            int x = (int) desert.x();
            int z = (int) desert.z();
            looking = CompletableFuture.supplyAsync(() -> best(land, middle, x, z), Util.backgroundExecutor()).exceptionally(failed -> {
                LOGGER.error("the search for a place to sleep failed, so the worm lies down where it is", failed);
                return new Spot(x, z, 0, 0);
            });
        }
    }

    static Optional<Desert.Bed> bed(ServerLevel level, Desert desert) {
        look(level, desert);
        if (!looking.isDone()) {
            return Optional.empty();
        }
        Spot best = looking.join();
        ChunkPos chunk = new ChunkPos(new BlockPos(best.x(), 0, best.z()));
        level.getChunkSource().addRegionTicket(TICKET, chunk, HELD_CHUNKS, chunk);
        if (!Land.loaded(level, chunk.getMiddleBlockPosition(0), LOADED_BLOCKS)) {
            return Optional.empty();
        }
        looking = null;
        return Optional.of(new Desert.Bed(Land.ground(level, best.x(), best.z()).above(), best.yaw()));
    }

    private static Spot best(Land land, BlockPos middle, int wormX, int wormZ) {
        long started = System.nanoTime();
        List<Spot> spots = new ArrayList<>();
        for (int dx = -LOOK_BLOCKS; dx <= LOOK_BLOCKS; dx += LOOK_STEP) {
            for (int dz = -LOOK_BLOCKS; dz <= LOOK_BLOCKS; dz += LOOK_STEP) {
                for (int way = 0; way < WAYS; way++) {
                    spots.add(new Spot(wormX + dx, wormZ + dz, way * 360f / WAYS, Math.hypot(dx, dz) / LOOK_BLOCKS));
                }
            }
        }
        spots.stream().flatMap(spot -> along(spot).stream()).map(at -> new BlockPos(Math.floorDiv(at.getX(), BODY_STEP) * BODY_STEP, 0, Math.floorDiv(at.getZ(), BODY_STEP) * BODY_STEP)).distinct().toList().parallelStream()
                .forEach(at -> land.wet(at.getX(), at.getZ()));
        Spot best = spots.stream().map(spot -> new Spot(spot.x(), spot.z(), spot.yaw(), spot.worth() + worth(land, middle, spot))).min(Comparator.comparingDouble(Spot::worth)).orElseThrow();
        LOGGER.info("the worm finds a place to sleep at {} {} in {} ms", best.x(), best.z(), (System.nanoTime() - started) / 1_000_000);
        return best;
    }

    private static List<BlockPos> along(Spot spot) {
        Vec3 way = Vec3.directionFromRotation(0, spot.yaw());
        List<BlockPos> body = new ArrayList<>();
        for (int along = -SandWorm.LENGTH; along <= BODY_STEP * 2; along += BODY_STEP) {
            body.add(new BlockPos(spot.x() + (int) (way.x * along), 0, spot.z() + (int) (way.z * along)));
        }
        return body;
    }

    private static double worth(Land land, BlockPos middle, Spot spot) {
        int least = Integer.MAX_VALUE;
        int most = Integer.MIN_VALUE;
        double bad = 0;
        for (BlockPos at : along(spot)) {
            int height = land.surface(at.getX(), at.getZ());
            least = Math.min(least, height);
            most = Math.max(most, height);
            bad += land.wet(at.getX(), at.getZ()) ? 8 : 0;
            bad += Rocks.near(middle, at.getX(), at.getZ(), ROCK_BLOCKS).stream().anyMatch(rock -> rock.kind() != Rocks.Kind.CRATER) ? 2 : 0;
        }
        return most - least + bad;
    }

    static void breathe(ServerLevel level, SandWorm worm) {
        long now = level.getGameTime() % BREATH_TICKS;
        if (now == 0) {
            level.playSound(null, worm.blockPosition(), Things.WORM_SLEEPS.get(), SoundSource.HOSTILE, 3, 1);
        }
        if (now < PUFF_TICKS && now % 2 == 0) {
            Vec3 way = Vec3.directionFromRotation(0, worm.getYRot());
            Vec3 mouth = worm.position().add(way.scale(4)).add(0, 0.4, 0);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RED_SAND.defaultBlockState()), mouth.x, mouth.y, mouth.z, 10, 1.6, 0.1, 1.6, 0.1);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        looking = null;
    }
}
