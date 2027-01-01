package io.github.roman16.wayfarer.dragon;

import io.github.roman16.wayfarer.Balance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class Scorch extends Entity {
    private static final int BURNING_TICKS = 15;
    private static final int CRACKLE_TICKS = 24;
    private static final int HURT_TICKS = 10;
    private static final int TICKS_A_SECOND = 20;
    private static final double TALL = 1.5;

    public Scorch(EntityType<? extends Scorch> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    public static int lasts() {
        return Balance.get().dragon().burnSeconds() * TICKS_A_SECOND;
    }

    public static int radius() {
        return Balance.get().dragon().scorchRadius();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        int radius = radius();
        if (level().isClientSide()) {
            double angle = random.nextDouble() * Math.PI * 2;
            double out = Math.sqrt(random.nextDouble()) * radius;
            level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, getX() + Math.cos(angle) * out, getY() + random.nextDouble(),
                    getZ() + Math.sin(angle) * out, 0, 0.06, 0);
            return;
        }
        if (tickCount % CRACKLE_TICKS == 1) {
            level().playSound(null, blockPosition(), SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE, 1.5f, 1);
        }
        if (tickCount % HURT_TICKS == 0) {
            for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, TALL, radius),
                    player -> player.position().subtract(position()).horizontalDistance() <= radius)) {
                player.setRemainingFireTicks(Math.max(player.getRemainingFireTicks(), BURNING_TICKS));
                player.hurt(damageSources().inFire(), Balance.get().dragon().burnDamage());
            }
        }
        if (tickCount > lasts()) {
            discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
