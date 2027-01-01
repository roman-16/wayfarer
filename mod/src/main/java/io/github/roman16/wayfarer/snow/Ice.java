package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Wayfarer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Ice {
    private static final double OPENS_BLOCKS = 8.2;
    private static final int CHECK_TICKS = 20;
    private static final int FREEZES_LIGHT = 9;
    private static final int MELTS_LIGHT = 11;
    private static final int SEEN_BLOCKS = 64;
    private static final int SLOWLY = 4;

    private Ice() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        ServerLevel level = server.overworld();
        Snow.of(server).lake().filter(tarn -> level.isPositionEntityTicking(tarn.lake()) && !level.getPlayers(player -> player.blockPosition().closerThan(tarn.lake(), SEEN_BLOCKS)).isEmpty()).ifPresent(tarn -> turn(level, tarn));
    }

    static void turn(ServerLevel level, Tarn tarn) {
        BlockPos shore = tarn.shore();
        boolean burns = CampfireBlock.isLitCampfire(level.getBlockState(shore));
        for (int dx = -Tarn.RADIUS; dx <= Tarn.RADIUS; dx++) {
            for (int dz = -Tarn.RADIUS; dz <= Tarn.RADIUS; dz++) {
                BlockPos at = tarn.lake().offset(dx, 0, dz);
                if (!tarn.over(at) || level.random.nextInt(SLOWLY) != 0 || !level.isLoaded(at)) {
                    continue;
                }
                boolean ice = level.getBlockState(at).is(Blocks.ICE);
                if (!ice && !level.getBlockState(at).is(Blocks.WATER)) {
                    continue;
                }
                boolean warm = burns && Vec3.atCenterOf(at).distanceTo(Vec3.atCenterOf(shore)) < OPENS_BLOCKS;
                int light = level.getBrightness(LightLayer.BLOCK, at.above());
                if (ice && (warm || light > MELTS_LIGHT)) {
                    level.setBlockAndUpdate(at, Blocks.WATER.defaultBlockState());
                    if (level.getBlockState(at.above()).is(Blocks.SNOW)) {
                        level.removeBlock(at.above(), false);
                    }
                    level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.01);
                    level.playSound(null, at, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.4f, 0.6f + level.random.nextFloat() * 0.3f);
                } else if (!ice && !warm && light < FREEZES_LIGHT && level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(0.4)).isEmpty()) {
                    level.setBlockAndUpdate(at, Blocks.ICE.defaultBlockState());
                    level.playSound(null, at, SoundEvents.POWDER_SNOW_PLACE, SoundSource.BLOCKS, 0.5f, 0.6f);
                }
            }
        }
    }
}
