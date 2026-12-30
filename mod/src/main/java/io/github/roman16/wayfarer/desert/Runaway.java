package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Runaway {
    private static final double FROM_SHARE = 0.55;
    private static final double RUN_PACE = 1.7;
    private static final double TO_SHARE = 1.1;
    private static final int ASIDE_DEGREES = 30;
    private static final int CHECK_TICKS = 20;
    private static final int FARTHEST = 44;
    private static final int NEAREST = 28;
    private static final int RUNS_BLOCKS = 16;

    private Runaway() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Desert desert = Desert.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || desert.middle().isEmpty() || desert.goatGone() || desert.done() || !Worm.unwatched(server.overworld(), desert)) {
            return;
        }
        ServerLevel level = server.overworld();
        for (ServerPlayer player : level.getPlayers(player -> player.isAlive() && !player.isSpectator() && desert.holds(player.getX(), player.getZ(), TO_SHARE) && !desert.holds(player.getX(), player.getZ(), FROM_SHARE))) {
            Optional<BlockPos> end = end(level, player);
            if (end.isPresent()) {
                run(level, desert, player, end.get());
                return;
            }
        }
    }

    private static Optional<BlockPos> end(ServerLevel level, ServerPlayer player) {
        Vec3 look = Vec3.directionFromRotation(0, player.getYHeadRot());
        for (int out = NEAREST; out <= FARTHEST; out += 4) {
            for (int degrees = -ASIDE_DEGREES; degrees <= ASIDE_DEGREES; degrees += 10) {
                Vec3 at = player.position().add(look.yRot((float) Math.toRadians(degrees)).scale(out));
                BlockPos top = Ground.top(level, Mth.floor(at.x), Mth.floor(at.z));
                if (level.getBlockState(top).is(Hearing.GROUND) && sees(level, player, top)) {
                    return Optional.of(top.above());
                }
            }
        }
        return Optional.empty();
    }

    private static boolean sees(ServerLevel level, ServerPlayer player, BlockPos top) {
        return level.clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(top.above()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    private static void run(ServerLevel level, Desert desert, ServerPlayer player, BlockPos end) {
        Vec3 way = Vec3.atBottomCenterOf(end).subtract(player.position()).multiply(1, 0, 1).normalize();
        Vec3 from = Vec3.atBottomCenterOf(end).add(new Vec3(-way.z, 0, way.x).scale(RUNS_BLOCKS));
        BlockPos start = Land.ground(level, Mth.floor(from.x), Mth.floor(from.z)).above();
        Goat goat = Works.spawn(level, EntityType.GOAT, Vec3.atBottomCenterOf(start), 0, made -> {});
        goat.getNavigation().moveTo(end.getX() + 0.5, end.getY(), end.getZ() + 0.5, RUN_PACE);
        goat.playSound(SoundEvents.GOAT_SCREAMING_AMBIENT, 3, 1);
        desert.loseGoat();
        Worm.eats(level, Vec3.atBottomCenterOf(end), goat::discard);
    }
}
