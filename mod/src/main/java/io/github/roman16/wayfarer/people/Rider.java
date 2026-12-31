package io.github.roman16.wayfarer.people;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.trip.Guards;
import io.github.roman16.wayfarer.trip.Scenes;
import io.github.roman16.wayfarer.walk.Burden;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Rider extends PathfinderMob {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Rider.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SITS = SynchedEntityData.defineId(Rider.class, EntityDataSerializers.BOOLEAN);
    private static final double CHASE_PACE = 1.15;
    private static final double RIDE_PACE = 1.6;
    private static final double ROUND_PACE = 0.7;
    private static final int PATH_TICKS = 20;
    private static final int SEE_BLOCKS = 32;
    private static final int UNSEEN_BLOCKS = 56;
    private static final int AWAY_BLOCKS = 24;
    public static final int LOOKS = 3;

    private boolean angry;
    private boolean guards;
    private boolean leaving;
    private Vec3 away = new Vec3(1, 0, 0);

    public Rider(EntityType<? extends Rider> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, SEE_BLOCKS);
    }

    public void arm(int look) {
        Balance.Riders balance = Balance.get().riders();
        entityData.set(LOOK, look);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health());
        setHealth(balance.health());
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(look == 0 ? Items.IRON_AXE : Items.IRON_SWORD));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
        builder.define(SITS, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, CHASE_PACE, true));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, SEE_BLOCKS, 1) {
            @Override
            public boolean canUse() {
                return !guards && super.canUse();
            }
        });
        targetSelector.addGoal(0, new HurtByTargetGoal(this).setAlertOthers());
    }

    public void guard() {
        guards = true;
    }

    public boolean sits() {
        return entityData.get(SITS);
    }

    public void sit(boolean down) {
        entityData.set(SITS, down);
    }

    public void calm() {
        angry = false;
        setTarget(null);
    }

    public void walk(Vec3 to) {
        if (tickCount % PATH_TICKS == 0 || getNavigation().isDone()) {
            getNavigation().moveTo(to.x, to.y, to.z, ROUND_PACE);
        }
    }

    public int look() {
        return entityData.get(LOOK);
    }

    public boolean captain() {
        return look() == 0;
    }

    public boolean angry() {
        return angry;
    }

    public boolean leaving() {
        return leaving;
    }

    public void goBack(Vec3 to) {
        setTarget(null);
        if (tickCount % PATH_TICKS == 0) {
            getNavigation().moveTo(to.x, to.y, to.z, CHASE_PACE);
        }
    }

    public void fight(LivingEntity target) {
        angry = true;
        leaving = false;
        sit(false);
        if (getVehicle() != null) {
            stopRiding();
        }
        if (isSleeping()) {
            stopSleeping();
        }
        setTarget(target);
    }

    public void leave(Vec3 towards) {
        leaving = true;
        angry = false;
        setTarget(null);
        away = new Vec3(towards.x, 0, towards.z).normalize();
    }

    public void ride(Vec3 to) {
        if (tickCount % PATH_TICKS == 0) {
            getNavigation().moveTo(to.x, to.y, to.z, RIDE_PACE);
        }
    }

    public void halt() {
        getNavigation().stop();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && leaving) {
            if (level().getNearestPlayer(this, UNSEEN_BLOCKS) == null) {
                if (getVehicle() instanceof Mob horse) {
                    horse.discard();
                }
                discard();
            } else {
                ride(position().add(away.scale(AWAY_BLOCKS)));
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = target.hurt(damageSources().mobAttack(this), Balance.get().riders().damage() * (1 + (float) Burden.more(getServer())));
        if (hurt) {
            setLastHurtMob(target);
        }
        return hurt;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof Player player && level() instanceof ServerLevel level) {
            if (guards) {
                Guards.alarm(level, player);
            } else {
                Scenes.attacked(level, player);
            }
        }
        return hurt;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel level) {
            Scenes.riderGone(level, this);
        }
        super.remove(reason);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("angry", angry);
        tag.putBoolean("guards", guards);
        tag.putDouble("away_x", away.x);
        tag.putDouble("away_z", away.z);
        tag.putBoolean("leaving", leaving);
        tag.putInt("look", look());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        angry = tag.getBoolean("angry");
        guards = tag.getBoolean("guards");
        away = new Vec3(tag.getDouble("away_x"), 0, tag.getDouble("away_z"));
        leaving = tag.getBoolean("leaving");
        entityData.set(LOOK, tag.getInt("look"));
    }
}
