package io.github.roman16.wayfarer.dragon;

import io.github.roman16.wayfarer.Balance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class FlownDragon extends Entity {
    private static final EntityDataAccessor<Integer> SEAT = SynchedEntityData.defineId(FlownDragon.class, EntityDataSerializers.INT);
    private static final double APART = 1.1;
    private static final double BACK_UP = 3.5;
    private static final double CLIMBS = 0.4;
    private static final double EASES = 0.08;
    private static final double EYES_AHEAD = 2.5;
    private static final double EYES_UP = 6;
    private static final double STEERS = 0.11;
    private static final float DIVES_DEGREES = 40;
    private static final float RISES_DEGREES = 32;
    private static final int AHEAD = 24;
    private static final int FLAP_TICKS = 24;
    private static final int HIGHEST = 480;
    private static final int LANDS_AHEAD = 6;
    private static final int LOWEST = 4;
    private static final int SEATS = 8;
    private static final int WIDE = 3;

    private boolean climbs;
    private boolean dives;
    private double pace;
    private double speed;
    private int lerps;
    private Vec3 lerpTo = Vec3.ZERO;
    private float lerpYaw;
    private float lerpPitch;

    public enum Seat {
        BACK,
        BLURRED,
        CLEAR
    }

    public FlownDragon(EntityType<? extends FlownDragon> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SEAT, Seat.BLURRED.ordinal());
    }

    public Seat seat() {
        return Seat.values()[entityData.get(SEAT)];
    }

    public void seat(Seat seat) {
        entityData.set(SEAT, seat.ordinal());
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < (seat() == Seat.BACK ? SEATS : 1);
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions size, float scale) {
        if (seat() == Seat.BACK) {
            return Vec3.directionFromRotation(0, getYRot()).scale(-APART * getPassengers().indexOf(passenger)).add(0, BACK_UP, 0);
        }
        return Vec3.directionFromRotation(0, getYRot()).scale(EYES_AHEAD).add(0, EYES_UP - passenger.getEyeHeight(), 0);
    }

    public void steers(double wanted, boolean up, boolean down) {
        pace = wanted;
        climbs = up;
        dives = down;
    }

    public double above() {
        return getY() - ground(position());
    }

    private double ground(Vec3 at) {
        int highest = level().getMinBuildHeight();
        for (int dx = -WIDE; dx <= WIDE; dx += WIDE) {
            for (int dz = -WIDE; dz <= WIDE; dz += WIDE) {
                highest = Math.max(highest, level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x) + dx, Mth.floor(at.z) + dz));
            }
        }
        return highest;
    }

    @Override
    public void tick() {
        super.tick();
        if (isControlledByLocalInstance() && getControllingPassenger() instanceof Player player) {
            flies(player);
        } else if (lerps > 0) {
            setPos(position().lerp(lerpTo, 1.0 / lerps));
            setYRot(Mth.rotLerp(1f / lerps, getYRot(), lerpYaw));
            setXRot(Mth.lerp(1f / lerps, getXRot(), lerpPitch));
            lerps--;
        }
        if (tickCount % FLAP_TICKS == 0 && level().isClientSide()) {
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.2f, 0.7f + random.nextFloat() * 0.2f, false);
        }
    }

    private void flies(Player player) {
        Balance.Flight balance = Balance.get().flight();
        float turns = Mth.wrapDegrees(player.getYRot() - getYRot());
        setYRot(getYRot() + Mth.clamp(turns * (float) STEERS, -balance.turns(), balance.turns()));
        float wanted = Mth.clamp(player.getXRot() + (dives ? DIVES_DEGREES : 0) - (climbs ? RISES_DEGREES : 0), -RISES_DEGREES, DIVES_DEGREES);
        setXRot(getXRot() + (wanted - getXRot()) * (float) EASES);
        boolean lands = seat() == Seat.BACK && dives;
        double wished = lands ? balance.slow() : Mth.lerp(pace, balance.slow(), balance.fast()) + getXRot() / DIVES_DEGREES * balance.dives();
        speed += (wished - speed) * EASES;
        Vec3 next = position().add(Vec3.directionFromRotation(getXRot(), getYRot()).scale(speed));
        double least = Math.max(ground(next), ground(next.add(Vec3.directionFromRotation(0, getYRot()).scale(lands ? LANDS_AHEAD : AHEAD)))) + (lands ? LOWEST : balance.least());
        double y = next.y < least ? Math.min(least, next.y + CLIMBS + (least - next.y) * EASES * 2) : Math.min(next.y, HIGHEST);
        setDeltaMovement(next.x - getX(), y - getY(), next.z - getZ());
        setPos(next.x, y, next.z);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        lerpTo = new Vec3(x, y, z);
        lerpYaw = yaw;
        lerpPitch = pitch;
        lerps = steps;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
