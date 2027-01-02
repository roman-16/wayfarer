package io.github.roman16.wayfarer.dragon;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Compasses;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class NearDragon extends Entity {
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(NearDragon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> LOOK = SynchedEntityData.defineId(NearDragon.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> REST = SynchedEntityData.defineId(NearDragon.class, EntityDataSerializers.INT);
    public static final int LANDS_TICKS = 60;
    private static final double CLIMB = 0.75;
    private static final double HEAD_BLOCKS = 7;
    private static final double HEARS_STEPS = 0.003;
    private static final double LOW = 5;
    private static final double ROUND = 72;
    private static final double SLOPE = 0.45;
    private static final double TURNS = 4;
    private static final double UP = 32;
    private static final float LOOKS_DEGREES = 70;
    private static final int FAR_BLOCKS = 176;
    private static final int FLAP_TICKS = 24;
    private static final int GONE_TICKS = 160;
    private static final int LISTENS_BLOCKS = 20;
    private static final int LISTENS_TICKS = 12;
    private static final int SNIFFS_TICKS = 70;
    private static final int VISITS_BLOCKS = 64;

    private int actSince;
    private double turned;
    private boolean sat;
    private Vec3 bell = Vec3.ZERO;
    private Vec3 from = Vec3.ZERO;
    private float fromYaw;
    private Vec3 perch = Vec3.ZERO;
    private Direction side = Direction.NORTH;
    private Runnable struck = () -> {};
    private Vec3 way = Vec3.ZERO;

    public enum Act {
        CIRCLES,
        DIVES,
        LANDS,
        RESTS,
        LEAVES
    }

    public enum Rest {
        CURLS,
        LIES,
        SITS
    }

    public NearDragon(EntityType<? extends NearDragon> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    public static NearDragon comes(ServerLevel level, Vec3 bell, Vec3 way, Runnable struck) {
        NearDragon dragon = new NearDragon(Things.NEAR_DRAGON.get(), level);
        dragon.bell = bell;
        dragon.struck = struck;
        Vec3 from = bell.add(way.scale(FAR_BLOCKS)).add(0, UP * 2, 0);
        dragon.moveTo(from.x, from.y, from.z, Compasses.yaw(from, bell), 0);
        level.addFreshEntity(dragon);
        return dragon;
    }

    public static NearDragon visits(ServerLevel level, Vec3 perch, Direction side, Rest rest, Runnable struck) {
        NearDragon dragon = new NearDragon(Things.NEAR_DRAGON.get(), level);
        dragon.bell = perch;
        dragon.struck = struck;
        dragon.entityData.set(REST, rest.ordinal());
        Vec3 from = perch.add(Vec3.atLowerCornerOf(side.getNormal()).scale(VISITS_BLOCKS)).add(0, UP, 0);
        dragon.moveTo(from.x, from.y, from.z, side.getOpposite().toYRot(), 0);
        level.addFreshEntity(dragon);
        dragon.land(perch, side);
        return dragon;
    }

    public static NearDragon departs(ServerLevel level, Vec3 at, float yaw) {
        NearDragon dragon = new NearDragon(Things.NEAR_DRAGON.get(), level);
        dragon.bell = at;
        dragon.moveTo(at.x, at.y, at.z, yaw, 0);
        level.addFreshEntity(dragon);
        dragon.leave();
        return dragon;
    }

    public double rounds() {
        return turned / 360;
    }

    public void awake(ServerLevel level) {
        if (level.getServer().getTickCount() % PassingDragon.AWAKE_TICKS == 0) {
            PassingDragon.awake(level, chunkPosition());
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ACT, 0);
        builder.define(LOOK, 0f);
        builder.define(REST, Rest.SITS.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACT.equals(key)) {
            sat |= act() == Act.RESTS;
            actSince = tickCount;
        }
    }

    public Act act() {
        return Act.values()[entityData.get(ACT)];
    }

    public float actTicks(float partial) {
        return tickCount - actSince + partial;
    }

    public boolean sat() {
        return sat;
    }

    public float look() {
        return entityData.get(LOOK);
    }

    public Rest rest() {
        return Rest.values()[entityData.get(REST)];
    }

    private void take(Act act) {
        entityData.set(ACT, act.ordinal());
        actSince = tickCount;
    }

    public double away() {
        return bell.subtract(position()).multiply(1, 0, 1).dot(way.lengthSqr() == 0 ? bell.subtract(position()).multiply(1, 0, 1).normalize() : way);
    }

    public boolean circles() {
        return act() == Act.CIRCLES && position().subtract(bell).horizontalDistance() < ROUND * 1.2;
    }

    public void dive() {
        way = bell.subtract(position()).multiply(1, 0, 1).normalize();
        take(Act.DIVES);
        roar(1);
    }

    public void pullUp() {
        way = Vec3.ZERO;
        take(Act.CIRCLES);
    }

    public void land(Vec3 at, Direction side) {
        from = position();
        fromYaw = getYRot();
        perch = at;
        this.side = side;
        take(Act.LANDS);
    }

    public void leave() {
        if (act() != Act.LEAVES) {
            way = act() == Act.RESTS || act() == Act.LANDS ? Vec3.atLowerCornerOf(side.getNormal()) : Vec3.directionFromRotation(0, getYRot());
            take(Act.LEAVES);
            roar(0.8f);
        }
    }

    public void roar(float pitch) {
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 6, pitch);
    }

    public Vec3 mouth() {
        return position().add(Vec3.directionFromRotation(0, getYRot()).scale(HEAD_BLOCKS)).add(0, 1, 0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return act() == Act.RESTS;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (act() == Act.RESTS && attacker instanceof Player && !level().isClientSide()) {
            struck.run();
        }
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (act() == Act.RESTS && source.getEntity() instanceof Player) {
            struck.run();
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        int since = tickCount - actSince;
        switch (act()) {
            case CIRCLES -> circle();
            case DIVES -> {
                double away = away();
                double wanted = bell.y + LOW + Math.min(UP, Math.abs(away) * SLOPE);
                moves(way.scale(Balance.get().bell().diveSpeed()).add(0, Mth.clamp(wanted - getY(), -CLIMB, CLIMB), 0));
                if (away < -ROUND) {
                    pullUp();
                }
            }
            case LANDS -> settles(since);
            case RESTS -> listens(level);
            case LEAVES -> {
                awake(level);
                moves(way.scale(Balance.get().dragon().speed()).add(0, CLIMB * 0.7, 0));
                if (since > GONE_TICKS) {
                    discard();
                }
            }
        }
        if (act() != Act.RESTS && tickCount % FLAP_TICKS == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 4, 0.8f + random.nextFloat() * 0.3f);
        }
    }

    private void circle() {
        Vec3 off = position().subtract(bell).multiply(1, 0, 1);
        double speed = Balance.get().bell().circleSpeed();
        Vec3 ahead;
        if (off.length() > ROUND * 1.2) {
            ahead = off.normalize().scale(-speed);
        } else {
            Vec3 round = new Vec3(-off.z, 0, off.x).normalize();
            ahead = round.add(off.normalize().scale(Mth.clamp((ROUND - off.length()) / ROUND, -1, 1))).normalize().scale(speed);
        }
        float yaw = Mth.approachDegrees(getYRot(), Compasses.yaw(Vec3.ZERO, ahead), (float) TURNS);
        Vec3 flies = Vec3.directionFromRotation(0, yaw).scale(speed);
        moves(flies.add(0, Mth.clamp(bell.y + UP - getY(), -CLIMB, CLIMB), 0));
        if (off.length() <= ROUND * 1.2) {
            turned += Mth.degreesDifferenceAbs(Compasses.yaw(bell, position()), Compasses.yaw(bell, bell.add(off)));
        }
    }

    private void moves(Vec3 by) {
        setPos(position().add(by));
        setYRot(Compasses.yaw(Vec3.ZERO, by));
        setXRot((float) -Math.toDegrees(Math.atan2(by.y, by.horizontalDistance())));
    }

    private void settles(int since) {
        double share = Math.min(1, since / (double) LANDS_TICKS);
        double eased = Mth.smoothstep(share);
        Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
        Vec3 before = perch.add(out.scale(16)).add(0, 7, 0);
        Vec3 first = from.lerp(before, eased);
        Vec3 at = first.lerp(before.lerp(perch, eased), eased);
        setPos(at);
        setYRot(Mth.rotLerp((float) eased, fromYaw, side.getOpposite().toYRot()));
        setXRot(0);
        if (since >= LANDS_TICKS) {
            setPos(perch);
            setYRot(side.getOpposite().toYRot());
            take(Act.RESTS);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 4, 0.5f);
            ((ServerLevel) level()).sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 24, 2, 0.2, 2, 0.02);
        }
    }

    private void listens(ServerLevel level) {
        if (tickCount % SNIFFS_TICKS == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_AMBIENT, SoundSource.HOSTILE, 0.8f, 0.5f);
        }
        if (tickCount % LISTENS_TICKS != 0) {
            return;
        }
        Optional<ServerPlayer> heard = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(position(), LISTENS_BLOCKS)
                && player.getKnownMovement().horizontalDistanceSqr() > HEARS_STEPS && !player.isCrouching()).stream().min(Comparator.comparingDouble(this::distanceToSqr));
        float turns = heard.map(player -> Mth.clamp(Mth.wrapDegrees(Compasses.yaw(position(), player.position()) - getYRot()), -LOOKS_DEGREES, LOOKS_DEGREES)).orElseGet(() -> random.nextInt(4) == 0 ? (random.nextFloat() - 0.5f) * LOOKS_DEGREES * 1.6f : look());
        entityData.set(LOOK, turns);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
