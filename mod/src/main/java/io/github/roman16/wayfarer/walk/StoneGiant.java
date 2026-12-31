package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.desert.Wound;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class StoneGiant extends PathfinderMob implements Enemy {
    public static final TagKey<Block> BREAKS = TagKey.create(Registries.BLOCK, Wayfarer.id("giant_breaks"));
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(StoneGiant.class, EntityDataSerializers.INT);
    private static final EntityDimensions ASLEEP = EntityDimensions.scalable(4.6f, 5.4f);
    private static final EntityDimensions AWAKE = EntityDimensions.scalable(3.4f, 8.6f).withEyeHeight(7.4f);
    private static final double BACK_FROM = 4;
    private static final double BACK_REACH = 3.2;
    private static final double HIGH = 4.5;
    private static final double HOME = 2.5;
    private static final double LEANS_REACH = 3.5;
    private static final double LOW_SHARE = 0.1;
    private static final double SHOT_SHARE = 0.5;
    private static final double SLAM_REACH = 6.8;
    private static final double SLAM_WIDE = 2.6;
    private static final double STOMP_REACH = 3.6;
    private static final double STOMP_WIDE = 4.4;
    private static final double TURNS_DEGREES = 5;
    private static final double WALKS = 0.13;
    private static final int AIMS_TICKS = 10;
    private static final int CRUMBLES_TICKS = 50;
    private static final int HANGS_ON_TICKS = 70;
    private static final int LOCKED_TICKS = 60;
    private static final int SCRATCH_TICKS = 40;
    private static final int STEP_TICKS = 22;
    private static final int STUCK_TICKS = 24;

    private BlockPos home = BlockPos.ZERO;
    private int locked;
    private int stanceSince;
    private int stuck;
    private Vec3 aim = Vec3.ZERO;

    public enum Stance {
        SLEEPS(0, 0),
        RISES(44, 0),
        WALKS(0, 0),
        SLAMS(44, 26),
        STOMPS(34, 18),
        LIES_DOWN(44, 0);

        private final int ticks;
        private final int hits;

        Stance(int ticks, int hits) {
            this.ticks = ticks;
            this.hits = hits;
        }

        public int ticks() {
            return ticks;
        }

        public int hits() {
            return hits;
        }
    }

    public StoneGiant(EntityType<? extends StoneGiant> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, WALKS).add(Attributes.STEP_HEIGHT, 2.1).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANCE, Stance.SLEEPS.ordinal());
    }

    @Override
    protected void registerGoals() {}

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STANCE.equals(key)) {
            stanceSince = tickCount;
            refreshDimensions();
        }
    }

    public Stance stance() {
        return Stance.values()[entityData.get(STANCE)];
    }

    public float stanceTicks(float partial) {
        return tickCount - stanceSince + partial;
    }

    private void take(Stance stance) {
        entityData.set(STANCE, stance.ordinal());
        stanceSince = tickCount;
    }

    public void lie(BlockPos ruin, int players) {
        home = ruin;
        Balance.Giant balance = Balance.get().giant();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health() + balance.healthPerPlayer() * (players - 1));
        setHealth(getMaxHealth());
        take(Stance.SLEEPS);
    }

    public BlockPos home() {
        return home;
    }

    public void wake() {
        if (stance() == Stance.SLEEPS && isAlive()) {
            take(Stance.RISES);
            playSound(Things.GIANT_WAKES.get(), 3, 1);
            shake(0.6f, Stance.RISES.ticks());
        }
    }

    private void shake(float strength, int ticks) {
        if (level() instanceof ServerLevel level) {
            level.getPlayers(player -> player.distanceTo(this) < 24).forEach(player -> PacketDistributor.sendToPlayer(player, new Wound.Shake(strength, ticks)));
        }
    }

    private List<ServerPlayer> hunters() {
        return ((ServerLevel) level()).getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && home.closerToCenterThan(player.position(), Balance.get().giant().homeBlocks()));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        int since = tickCount - stanceSince;
        switch (stance()) {
            case SLEEPS -> {
                setDeltaMovement(0, getDeltaMovement().y, 0);
                return;
            }
            case RISES -> {
                if (since >= Stance.RISES.ticks()) {
                    take(Stance.WALKS);
                }
                return;
            }
            case LIES_DOWN -> {
                if (since >= Stance.LIES_DOWN.ticks()) {
                    setHealth(getMaxHealth());
                    take(Stance.SLEEPS);
                }
                return;
            }
            default -> {}
        }
        List<ServerPlayer> near = hunters();
        carry(near);
        Optional<ServerPlayer> prey = near.stream().filter(player -> player.getVehicle() != this).min(Comparator.comparingDouble(this::distanceToSqr));
        switch (stance()) {
            case SLAMS -> {
                if (since < AIMS_TICKS) {
                    prey.ifPresent(player -> aim = player.position());
                    turn(aim);
                }
                if (since == Stance.SLAMS.hits()) {
                    slam();
                }
                rests(since);
            }
            case STOMPS -> {
                if (since == Stance.STOMPS.hits()) {
                    stomp();
                }
                rests(since);
            }
            default -> {
                if (near.isEmpty()) {
                    goes();
                } else {
                    prey.ifPresent(this::hunt);
                }
            }
        }
    }

    private void rests(int since) {
        if (since >= stance().ticks()) {
            take(Stance.WALKS);
        }
    }

    private void goes() {
        Vec3 bed = Vec3.atBottomCenterOf(home);
        if (position().subtract(bed).horizontalDistance() < HOME) {
            take(Stance.LIES_DOWN);
        } else {
            walk(bed);
        }
    }

    private void hunt(ServerPlayer prey) {
        double away = prey.position().subtract(position()).horizontalDistance();
        boolean above = prey.getY() > getY() + 2.5;
        if (away < STOMP_REACH && !above) {
            take(Stance.STOMPS);
        } else if (away < (above ? LEANS_REACH : SLAM_REACH) || stuck > STUCK_TICKS && away < SLAM_REACH) {
            stuck = 0;
            aim = prey.position();
            take(Stance.SLAMS);
            playSound(Things.GIANT_LIFTS.get(), 2, 1);
        } else if (stuck > STUCK_TICKS) {
            stuck = 0;
            aim = position().add(prey.position().subtract(position()).multiply(1, 0, 1).normalize().scale(3)).add(0, 2, 0);
            take(Stance.SLAMS);
        } else {
            walk(prey.position());
        }
    }

    private void turn(Vec3 to) {
        float yaw = Mth.approachDegrees(getYRot(), Compasses.yaw(position(), to), (float) TURNS_DEGREES);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void walk(Vec3 to) {
        turn(to);
        Vec3 way = Vec3.directionFromRotation(0, getYRot()).scale(WALKS);
        setDeltaMovement(way.x, getDeltaMovement().y, way.z);
        stuck = horizontalCollision ? stuck + 1 : 0;
        if (tickCount % STEP_TICKS == 0) {
            playSound(Things.GIANT_STEPS.get(), 2, 0.9f + random.nextFloat() * 0.2f);
            shake(0.25f, 6);
        }
    }

    private float strong(double damage) {
        return (float) (damage * getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    private void slam() {
        ServerLevel level = (ServerLevel) level();
        Vec3 far = aim.subtract(position()).multiply(1, 0, 1);
        Vec3 at = far.length() > SLAM_REACH ? position().add(far.normalize().scale(SLAM_REACH)).with(Direction.Axis.Y, aim.y) : aim;
        for (BlockPos block : BlockPos.betweenClosed(BlockPos.containing(at.add(-3, -3, -3)), BlockPos.containing(at.add(3, 3, 3)))) {
            if (block.getY() >= getBlockY() && Vec3.atCenterOf(block).distanceTo(at) < SLAM_WIDE + random.nextDouble() * 0.6 && level.getBlockState(block).is(BREAKS)) {
                level.destroyBlock(block.immutable(), false, this);
            }
        }
        level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, SLAM_WIDE * 2, SLAM_WIDE * 2, SLAM_WIDE * 2), other -> other != this && other.getVehicle() != this && other.distanceToSqr(at) < SLAM_WIDE * SLAM_WIDE).forEach(other -> strike(other, Balance.get().giant().slam(), 0.7));
        burst(level, at);
    }

    private void stomp() {
        ServerLevel level = (ServerLevel) level();
        level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(STOMP_WIDE), other -> other != this && other.getVehicle() != this && other.getY() < getY() + 2 && other.position().subtract(position()).horizontalDistance() < STOMP_WIDE)
                .forEach(other -> strike(other, Balance.get().giant().stomp(), 1.1));
        burst(level, position().add(getLookAngle().multiply(1, 0, 1).normalize().scale(1.5)));
    }

    private void strike(LivingEntity other, double damage, double throwsBack) {
        if (other.hurt(damageSources().mobAttack(this), strong(damage))) {
            Vec3 away = other.position().subtract(position()).multiply(1, 0, 1).normalize();
            other.push(away.x * throwsBack, 0.45, away.z * throwsBack);
            other.hurtMarked = true;
        }
    }

    private void burst(ServerLevel level, Vec3 at) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE_BRICKS.defaultBlockState()), at.x, at.y + 0.3, at.z, 60, 1.4, 0.4, 1.4, 0.2);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.2, at.z, 8, 1.2, 0.2, 1.2, 0.02);
        level.playSound(null, at.x, at.y, at.z, Things.GIANT_HITS.get(), SoundSource.HOSTILE, 3, 1);
        shake(0.7f, 10);
    }

    private void carry(List<ServerPlayer> near) {
        locked = Math.max(0, locked - 1);
        if (getFirstPassenger() instanceof ServerPlayer rider) {
            if (locked == 0) {
                rider.stopRiding();
                Vec3 off = Vec3.directionFromRotation(0, getYRot() + 180);
                rider.teleportTo(getX() + off.x * 2.4, getY() + BACK_FROM + 2, getZ() + off.z * 2.4);
                rider.setDeltaMovement(off.x * 0.8, 0.5, off.z * 0.8);
                rider.hurtMarked = true;
                locked = LOCKED_TICKS;
                playSound(Things.GIANT_LIFTS.get(), 2, 1.3f);
            }
            return;
        }
        if (locked > 0) {
            return;
        }
        near.stream().filter(this::lands).findFirst().ifPresent(player -> {
            if (player.startRiding(this, true)) {
                locked = HANGS_ON_TICKS;
                player.resetFallDistance();
                Trip.of(player.server).say("giant.ridden");
            }
        });
    }

    private boolean lands(ServerPlayer player) {
        Vec3 off = player.position().subtract(position());
        boolean behind = off.multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, getYRot())) < 0.2 || off.y > getBbHeight() - 1.5;
        return !player.onGround() && !player.isPassenger() && !player.getAbilities().flying && off.y > BACK_FROM && off.y < getBbHeight() + 1.5 && off.horizontalDistance() < BACK_REACH && behind;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity rider, EntityDimensions dimensions, float scale) {
        return new Vec3(0, 6.6, -1.9).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    public boolean canRiderInteract() {
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity rider) {
        return getPassengers().isEmpty() && stance() != Stance.SLEEPS;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return stance() == Stance.SLEEPS || stance() == Stance.LIES_DOWN ? ASLEEP : AWAKE;
    }

    @Override
    public boolean canBeCollidedWith() {
        return isAlive() && stance() == Stance.SLEEPS;
    }

    @Override
    public boolean isPickable() {
        return stance() != Stance.SLEEPS && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {}

    private boolean high(Entity by) {
        return by.getVehicle() == this || by.getY() >= getY() + HIGH;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (stance() == Stance.SLEEPS || stance() == Stance.RISES || !(source.getEntity() instanceof LivingEntity by)) {
            return false;
        }
        boolean shot = source.getDirectEntity() != by;
        if (high(by)) {
            return super.hurt(source, shot ? (float) (amount * SHOT_SHARE) : amount);
        }
        if (invulnerableTime <= SCRATCH_TICKS / 4) {
            playSound(Things.GIANT_SCRATCHED.get(), 1.2f, 1);
            if (by instanceof ServerPlayer player && !Trip.of(player.server).said("giant.scratched")) {
                Trip.of(player.server).say("giant.scratched");
                Talks.narrate(player.server, "giant.wayfarer.scratched");
            }
        }
        return super.hurt(source, (float) (amount * LOW_SHARE));
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        ejectPassengers();
        if (level() instanceof ServerLevel level && !Trip.of(level.getServer()).said("giant.dead")) {
            Trip.of(level.getServer()).say("giant.dead");
            ItemEntity hammer = spawnAtLocation(new ItemStack(Things.GIANTS_HAMMER.get()));
            if (hammer != null) {
                hammer.setUnlimitedLifetime();
            }
        }
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (level() instanceof ServerLevel level) {
            if (deathTime % 6 == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSSY_STONE_BRICKS.defaultBlockState()), getX(), getY() + 4, getZ(), 40, 1.6, 2, 1.6, 0.1);
                playSound(Things.GIANT_HITS.get(), 1.5f, 0.7f + random.nextFloat() * 0.4f);
            }
            if (deathTime >= CRUMBLES_TICKS && !isRemoved()) {
                remove(RemovalReason.KILLED);
            }
        }
    }

    public float crumbled(float partial) {
        return Math.min(1, (deathTime == 0 ? 0 : deathTime + partial) / CRUMBLES_TICKS);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Things.GIANT_HURTS.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Things.GIANT_FALLS.get();
    }

    @Override
    protected float getSoundVolume() {
        return 2;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("home", NbtUtils.writeBlockPos(home));
        tag.putBoolean("sleeps", stance() == Stance.SLEEPS);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = NbtUtils.readBlockPos(tag, "home").orElse(BlockPos.ZERO);
        take(tag.getBoolean("sleeps") ? Stance.SLEEPS : Stance.WALKS);
    }
}
