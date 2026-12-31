package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class TreeArcher extends PathfinderMob {
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(TreeArcher.class, EntityDataSerializers.INT);
    private static final double ARROW_SPEED = 2.6;
    private static final double DROP = 0.05;
    private static final double GROUND_PACE = 1.15;
    private static final double HOP = 4.5;
    private static final double REACHED_BLOCKS = 8;
    private static final double STRIKE_BLOCKS = 2.4;
    private static final int GLINT_TICKS = 12;
    private static final int GONE_BLOCKS = 72;
    private static final int LEAP_TICKS = 26;
    private static final int REST_LEAST = 24;
    private static final int REST_MOST = 50;
    private static final int STRIKE_TICKS = 22;
    private static final int TRAIL = 14;
    private static final List<BlockPos> SPOTS = List.of(new BlockPos(1, 0, 0), new BlockPos(1, 0, 1), new BlockPos(0, 0, 1), new BlockPos(-1, 0, 1), new BlockPos(-1, 0, 0), new BlockPos(0, 0, -1), new BlockPos(1, 0, -1));

    private int at;
    private Vec3 from = Vec3.ZERO;
    private List<BlockPos> perches = List.of();
    private int until;
    private UUID target;

    public enum Stance {
        DRAWS,
        FIGHTS,
        LEAPS,
        RESTS
    }

    public TreeArcher(EntityType<? extends TreeArcher> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANCE, Stance.RESTS.ordinal());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public Stance stance() {
        return Stance.values()[entityData.get(STANCE)];
    }

    private void take(Stance stance, int ticks) {
        entityData.set(STANCE, stance.ordinal());
        until = tickCount + ticks;
    }

    public void perch(List<BlockPos> places, int players) {
        perches = List.copyOf(places);
        Balance.Archer balance = Balance.get().archer();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health() + balance.healthPerPlayer() * (players - 1));
        setHealth(getMaxHealth());
        arm(new ItemStack(Things.HER_BOW.get()));
        take(Stance.RESTS, REST_MOST);
    }

    private void arm(ItemStack stack) {
        setItemSlot(EquipmentSlot.MAINHAND, stack);
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    private boolean perched() {
        return stance() != Stance.FIGHTS && stance() != Stance.LEAPS;
    }

    private List<ServerPlayer> hunters(double reach) {
        return ((ServerLevel) level()).getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && player.distanceTo(this) < reach);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (perches.isEmpty()) {
            return;
        }
        if (stance() == Stance.LEAPS) {
            leap();
            return;
        }
        List<ServerPlayer> near = hunters(stance() == Stance.FIGHTS ? GONE_BLOCKS / 2.0 : Balance.get().archer().seesBlocks());
        if (near.isEmpty()) {
            alone();
            return;
        }
        if (stance() == Stance.FIGHTS) {
            fight(near.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElseThrow());
            return;
        }
        if (near.stream().anyMatch(player -> player.position().subtract(position()).horizontalDistance() < REACHED_BLOCKS)) {
            flee();
            return;
        }
        ServerPlayer mark = near.stream().filter(player -> player.getUUID().equals(target)).findFirst().orElse(near.getFirst());
        getLookControl().setLookAt(mark, 30, 60);
        setYBodyRot(getYHeadRot());
        if (stance() == Stance.RESTS && tickCount >= until && near.stream().noneMatch(this::hasLineOfSight)) {
            step(near.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElseThrow());
        } else if (stance() == Stance.RESTS) {
            near.stream().filter(this::hasLineOfSight).min(Comparator.comparingDouble(this::distanceToSqr)).filter(player -> tickCount >= until).ifPresent(this::draw);
        } else if (until - tickCount == GLINT_TICKS) {
            glint();
        } else if (tickCount >= until) {
            loose(mark);
        }
    }

    private void step(ServerPlayer mark) {
        BlockPos trunk = perches.get(at).west();
        Vec3 way = mark.position().subtract(Vec3.atBottomCenterOf(trunk)).multiply(1, 0, 1).normalize();
        SPOTS.stream().map(trunk::offset).max(Comparator.comparingDouble(spot -> Vec3.atLowerCornerOf(spot.subtract(trunk)).normalize().dot(way))).ifPresent(spot -> setPos(Vec3.atBottomCenterOf(spot)));
        until = tickCount + REST_LEAST / 2;
    }

    private void draw(ServerPlayer mark) {
        target = mark.getUUID();
        take(Stance.DRAWS, Balance.get().archer().drawTicks());
        startUsingItem(InteractionHand.MAIN_HAND);
        level().playSound(null, getX(), getY(), getZ(), Things.BOW_CREAKS.get(), SoundSource.HOSTILE, 3, 1);
    }

    private void glint() {
        Vec3 tip = getEyePosition().add(getLookAngle().scale(0.8));
        ((ServerLevel) level()).sendParticles(ParticleTypes.END_ROD, tip.x, tip.y - 0.2, tip.z, 3, 0.05, 0.05, 0.05, 0.01);
    }

    private void loose(ServerPlayer mark) {
        stopUsingItem();
        take(Stance.RESTS, REST_LEAST + random.nextInt(REST_MOST - REST_LEAST));
        if (!hasLineOfSight(mark)) {
            return;
        }
        ServerLevel level = (ServerLevel) level();
        Vec3 to = mark.getEyePosition().subtract(0, 0.4, 0).subtract(getEyePosition());
        Arrow arrow = new Arrow(level, this, new ItemStack(Items.ARROW), null);
        double flight = to.length() / ARROW_SPEED;
        arrow.shoot(to.x, to.y + DROP / 2 * flight * flight, to.z, (float) ARROW_SPEED, 0.6f);
        arrow.setBaseDamage(Balance.get().archer().shot() * (1 + Burden.more(level.getServer())) / ARROW_SPEED);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        level.addFreshEntity(arrow);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 3, 0.8f);
        Vec3 way = to.normalize();
        for (int each = 1; each < TRAIL; each++) {
            Vec3 along = getEyePosition().add(way.scale(each * 0.7));
            level.sendParticles(ParticleTypes.CRIT, along.x, along.y, along.z, 1, 0, 0, 0, 0);
        }
    }

    private void flee() {
        stopUsingItem();
        from = position();
        at++;
        take(Stance.LEAPS, LEAP_TICKS);
        setNoGravity(true);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.HOSTILE, 2, 0.7f);
    }

    private Vec3 landing() {
        if (at < perches.size()) {
            return Vec3.atBottomCenterOf(perches.get(at));
        }
        BlockPos last = perches.getLast();
        return Vec3.atBottomCenterOf(Land.ground((ServerLevel) level(), last.getX() + 3, last.getZ()).above());
    }

    private void leap() {
        double share = 1 - (until - tickCount) / (double) LEAP_TICKS;
        Vec3 to = landing();
        if (share < 1) {
            Vec3 next = from.lerp(to, share).add(0, HOP * 4 * share * (1 - share), 0);
            setYRot(Compasses.yaw(from, to));
            setYBodyRot(getYRot());
            setPos(next);
            hurtMarked = true;
            return;
        }
        setPos(to);
        setDeltaMovement(Vec3.ZERO);
        resetFallDistance();
        setNoGravity(false);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.AZALEA_LEAVES_FALL, SoundSource.HOSTILE, 2, 0.8f);
        if (at < perches.size()) {
            take(Stance.RESTS, REST_LEAST);
        } else {
            arm(new ItemStack(Items.IRON_SWORD));
            take(Stance.FIGHTS, STRIKE_TICKS);
        }
    }

    private void fight(ServerPlayer hunter) {
        getLookControl().setLookAt(hunter, 40, 40);
        if (distanceTo(hunter) > STRIKE_BLOCKS) {
            getNavigation().moveTo(hunter, GROUND_PACE);
        } else if (tickCount >= until) {
            until = tickCount + STRIKE_TICKS;
            swing(InteractionHand.MAIN_HAND);
            hunter.hurt(damageSources().mobAttack(this), Balance.get().archer().knife() * (1 + (float) Burden.more(getServer())));
        }
    }

    private void alone() {
        if (isUsingItem()) {
            stopUsingItem();
        }
        if (!hunters(GONE_BLOCKS).isEmpty()) {
            return;
        }
        if (at > 0 || !blockPosition().equals(perches.getFirst())) {
            at = 0;
            arm(new ItemStack(Things.HER_BOW.get()));
            Vec3 home = landing();
            getNavigation().stop();
            teleportTo(home.x, home.y, home.z);
            take(Stance.RESTS, REST_MOST);
        }
        setHealth(getMaxHealth());
    }

    @Override
    public boolean isPushable() {
        return !perched() && super.isPushable();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (!perched()) {
            super.knockback(strength, x, z);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && !Trip.of(level.getServer()).said("archer.dead")) {
            Trip.of(level.getServer()).say("archer.dead");
            ItemEntity bow = spawnAtLocation(new ItemStack(Things.HER_BOW.get()));
            if (bow != null) {
                bow.setUnlimitedLifetime();
            }
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("at", at);
        tag.putLongArray("perches", perches.stream().map(BlockPos::asLong).toList());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        at = tag.getInt("at");
        perches = Arrays.stream(tag.getLongArray("perches")).mapToObj(BlockPos::of).toList();
        take(at < perches.size() || perches.isEmpty() ? Stance.RESTS : Stance.FIGHTS, REST_MOST);
        setNoGravity(false);
    }
}
