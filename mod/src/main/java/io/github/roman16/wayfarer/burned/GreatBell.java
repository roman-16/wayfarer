package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Works;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class GreatBell extends Entity {
    private static final EntityDataAccessor<Boolean> BURIED = SynchedEntityData.defineId(GreatBell.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> RUNG = SynchedEntityData.defineId(GreatBell.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SOFT = SynchedEntityData.defineId(GreatBell.class, EntityDataSerializers.INT);
    public static final int MELTS_TICKS = 50;
    private static final int DRIPS_EVERY = 6;
    private static final int STRUCK_TICKS = 8;

    private int meltsSince;
    private int softSince;
    private int struckAt = -STRUCK_TICKS;
    private int swingsSince = -Integer.MAX_VALUE / 2;

    public GreatBell(EntityType<? extends GreatBell> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static GreatBell hang(ServerLevel level, Vec3 at, float yaw, int soft, boolean buried) {
        return Works.spawn(level, Things.GREAT_BELL.get(), at, yaw, bell -> {
            bell.entityData.set(BURIED, buried);
            bell.entityData.set(SOFT, soft);
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BURIED, false);
        builder.define(RUNG, 0);
        builder.define(SOFT, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (RUNG.equals(key) && entityData.get(RUNG) > 0) {
            swingsSince = tickCount;
        } else if (SOFT.equals(key)) {
            softSince = tickCount;
        }
    }

    public boolean buried() {
        return entityData.get(BURIED);
    }

    public int soft() {
        return entityData.get(SOFT);
    }

    public float softTicks(float partial) {
        return tickCount - softSince + partial;
    }

    public float swing(float partial) {
        float ticks = tickCount - swingsSince + partial;
        return (float) (Math.sin(ticks * 0.22) * Math.exp(-ticks * 0.025) * 0.38);
    }

    void soften(int soft) {
        entityData.set(SOFT, soft);
    }

    public void swing() {
        entityData.set(RUNG, entityData.get(RUNG) + 1);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 8, 0.5f);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 4, 0.55f);
    }

    private void struck() {
        if (level() instanceof ServerLevel level && tickCount - struckAt >= STRUCK_TICKS) {
            struckAt = tickCount;
            Luring.strikes(level, this);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND) {
            struck();
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        struck();
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) {
            struck();
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        int soft = soft();
        if (level().isClientSide()) {
            if (soft > 0 && random.nextInt(DRIPS_EVERY) < soft * 2) {
                double angle = random.nextDouble() * Math.PI * 2;
                level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.LAVA : ParticleTypes.DRIPPING_LAVA, getX() + Math.cos(angle) * 1.2, getY() + 0.1, getZ() + Math.sin(angle) * 1.2, 0, 0, 0);
            }
            return;
        }
        if (soft >= BurnedTown.SOFTEST && ++meltsSince >= MELTS_TICKS) {
            discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
