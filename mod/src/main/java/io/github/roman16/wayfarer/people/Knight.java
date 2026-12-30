package io.github.roman16.wayfarer.people;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.walk.Burden;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Knight extends PathfinderMob {
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(Knight.class, EntityDataSerializers.INT);
    private static final double APPROACH_PACE = 1;
    private static final double CLOSE = 3.2;
    private static final double CROWDED = 2.4;
    private static final double GUARD = 0.5;
    private static final double LINE_HALF = 0.9;
    private static final double LUNGE = 0.45;
    private static final double NARROW_MORE = 0.75;
    private static final double SHOVE = 0.6;
    private static final double SHOVE_BLOCKS = 2.2;
    private static final double SWEEP_DEGREES = 110;
    private static final int BREATH_TICKS = 12;
    private static final int DRAWN_BLOCKS = 7;
    private static final int HEAL_TICKS = 10;
    private static final int STUCK_TICKS = 14;

    private BlockPos home = BlockPos.ZERO;
    private Direction facing = Direction.NORTH;
    private boolean fighting;
    private Stance last = Stance.READY;
    private int until;
    private int stanceSince;

    public enum Stance {
        READY,
        SWEEP,
        SWEPT,
        OVERHEAD,
        STRUCK,
        THRUST,
        THRUSTED,
        STAGGERED;

        boolean winding() {
            return this == SWEEP || this == OVERHEAD || this == THRUST;
        }

        boolean open() {
            return this == SWEPT || this == STRUCK || this == THRUSTED || this == STAGGERED;
        }
    }

    public Knight(EntityType<? extends Knight> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    public void guard(BlockPos home, Direction facing) {
        this.home = home;
        this.facing = facing;
        setYRot(facing.toYRot());
        setYHeadRot(facing.toYRot());
        setYBodyRot(facing.toYRot());
        dress(EquipmentSlot.HEAD, Items.NETHERITE_HELMET);
        dress(EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE);
        dress(EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS);
        dress(EquipmentSlot.FEET, Items.NETHERITE_BOOTS);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Things.LONGSWORD.get()));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0);
        }
        harden(1);
    }

    private void dress(EquipmentSlot slot, Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        setItemSlot(slot, stack);
    }

    private void harden(int players) {
        Balance.Knight balance = Balance.get().knight();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health() + balance.healthPerPlayer() * (players - 1));
        setHealth(getMaxHealth());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANCE, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public Stance stance() {
        return Stance.values()[entityData.get(STANCE)];
    }

    public float stanceTicks(float partial) {
        return tickCount - stanceSince + partial;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STANCE.equals(key)) {
            stanceSince = tickCount;
        }
    }

    public static int ticks(Stance stance) {
        Balance.Knight balance = Balance.get().knight();
        return switch (stance) {
            case SWEEP -> balance.sweepTicks();
            case OVERHEAD -> balance.overheadTicks();
            case THRUST -> balance.thrustTicks();
            case SWEPT, THRUSTED -> balance.recoverTicks();
            case STRUCK -> balance.recoverTicks() + STUCK_TICKS;
            case STAGGERED -> balance.staggerTicks();
            case READY -> BREATH_TICKS;
        };
    }

    private void take(Stance stance) {
        entityData.set(STANCE, stance.ordinal());
        until = tickCount + ticks(stance);
    }

    private static boolean drawn(Player player) {
        Item held = player.getMainHandItem().getItem();
        return held instanceof SwordItem || held instanceof AxeItem;
    }

    private List<Player> players(double reach) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(reach),
                player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && player.distanceToSqr(this) <= reach * reach);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!fighting) {
            stand();
            return;
        }
        Optional<Player> opponent = players(Balance.get().knight().homeBlocks()).stream().filter(this::faces).min(Comparator.comparingDouble(this::distanceToSqr));
        if (opponent.isEmpty()) {
            fighting = false;
            setTarget(null);
            take(Stance.READY);
            return;
        }
        fight(opponent.get());
    }

    private boolean faces(Player player) {
        return !player.isInWater() && player.position().closerThan(Vec3.atCenterOf(home), Balance.get().knight().homeBlocks());
    }

    private void stand() {
        if (!position().closerThan(Vec3.atBottomCenterOf(home), 1)) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, APPROACH_PACE);
        } else {
            getNavigation().stop();
        }
        if (tickCount % HEAL_TICKS == 0 && getHealth() < getMaxHealth()) {
            heal(1);
        }
        List<Player> near = players(Balance.get().knight().noticeBlocks());
        near.stream().min(Comparator.comparingDouble(this::distanceToSqr)).ifPresentOrElse(player -> {
            getLookControl().setLookAt(player, 30, 30);
            if (player.isInWater()) {
                return;
            }
            if (drawn(player) && player.closerThan(this, DRAWN_BLOCKS) && hasLineOfSight(player)) {
                challenge(player);
            } else if (player.closerThan(this, SHOVE_BLOCKS)) {
                shove(player);
            }
        }, () -> getLookControl().setLookAt(getX() + facing.getStepX() * 4.0, getEyeY(), getZ() + facing.getStepZ() * 4.0));
    }

    private void challenge(Player player) {
        fighting = true;
        setTarget(player);
        if (getHealth() >= getMaxHealth()) {
            harden(Math.max(1, players(Balance.get().knight().homeBlocks()).size()));
        }
        playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.5f, 0.7f);
        take(Stance.READY);
    }

    private void shove(Player player) {
        Vec3 along = new Vec3(facing.getStepX(), 0, facing.getStepZ());
        double side = player.position().subtract(position()).dot(along) >= 0 ? 1 : -1;
        player.setDeltaMovement(along.scale(side * SHOVE).add(0, 0.1, 0));
        player.hurtMarked = true;
        if (tickCount % HEAL_TICKS == 0) {
            playSound(SoundEvents.SHIELD_BLOCK, 0.6f, 0.8f);
        }
    }

    private void fight(Player opponent) {
        setTarget(opponent);
        Stance stance = stance();
        if (stance.winding() && tickCount < until - ticks(stance) / 3 || stance == Stance.READY) {
            face(opponent);
        }
        if (tickCount < until) {
            if (stance == Stance.READY) {
                approach(opponent);
            }
            return;
        }
        switch (stance) {
            case READY -> {
                if (distanceTo(opponent) <= Balance.get().knight().reach()) {
                    getNavigation().stop();
                    getMoveControl().strafe(0, 0);
                    take(next());
                    playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1, 0.6f);
                } else {
                    approach(opponent);
                }
            }
            case SWEEP -> sweep();
            case OVERHEAD -> overhead();
            case THRUST -> thrust();
            default -> take(Stance.READY);
        }
    }

    private void approach(Player opponent) {
        double apart = distanceTo(opponent);
        if (apart > CLOSE) {
            getNavigation().moveTo(opponent, APPROACH_PACE);
        } else {
            getNavigation().stop();
            if (apart < CROWDED) {
                getMoveControl().strafe(-1, 0);
            }
        }
    }

    private void face(LivingEntity opponent) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(opponent.getX() - getX()), opponent.getZ() - getZ()));
        setYRot(yaw);
        setYBodyRot(yaw);
        getLookControl().setLookAt(opponent, 60, 60);
    }

    private Stance next() {
        List<Stance> moves = List.of(Stance.SWEEP, Stance.OVERHEAD, Stance.THRUST).stream().filter(move -> move != last).toList();
        last = moves.get(random.nextInt(moves.size()));
        return last;
    }

    private Vec3 ahead() {
        return Vec3.directionFromRotation(0, getYRot());
    }

    private boolean line(LivingEntity target, double reach) {
        Vec3 off = target.position().subtract(position());
        double along = off.dot(ahead());
        return along > 0 && along <= reach && off.subtract(ahead().scale(along)).horizontalDistance() <= LINE_HALF;
    }

    private void sweep() {
        double reach = Balance.get().knight().reach();
        for (Player player : players(reach)) {
            float yaw = (float) Math.toDegrees(Math.atan2(-(player.getX() - getX()), player.getZ() - getZ()));
            if (Mth.degreesDifferenceAbs(yaw, getYRot()) <= SWEEP_DEGREES) {
                strike(player, Balance.get().knight().damageSweep());
            }
        }
        if (level() instanceof ServerLevel level) {
            Vec3 at = position().add(ahead().scale(1.5)).add(0, 1, 0);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.7f);
        take(Stance.SWEPT);
    }

    private void overhead() {
        double reach = Balance.get().knight().reach() + NARROW_MORE;
        players(reach).stream().filter(player -> line(player, reach)).forEach(player -> strike(player, Balance.get().knight().damageOverhead()));
        playSound(SoundEvents.ANVIL_LAND, 0.4f, 1.4f);
        take(Stance.STRUCK);
    }

    private void thrust() {
        Vec3 ahead = ahead();
        double reach = Balance.get().knight().reach() + NARROW_MORE * 2;
        setDeltaMovement(ahead.scale(getTarget() == null ? 0 : Math.max(0, distanceTo(getTarget()) - CROWDED) * LUNGE));
        playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1, 0.8f);
        for (Player player : players(reach)) {
            if (!line(player, reach)) {
                continue;
            }
            if (player.isBlocking() && player.getLookAngle().dot(ahead) < 0) {
                playSound(SoundEvents.SHIELD_BLOCK, 1.5f, 0.6f);
                setDeltaMovement(ahead.scale(-SHOVE));
                take(Stance.STAGGERED);
                return;
            }
            strike(player, Balance.get().knight().damageThrust());
        }
        take(Stance.THRUSTED);
    }

    private void strike(Player player, float damage) {
        boolean blocking = player.isBlocking();
        player.hurt(damageSources().mobAttack(this), damage * (1 + (float) Burden.more(getServer())));
        if (blocking) {
            player.disableShield();
        }
        player.knockback(0.5, getX() - player.getX(), getZ() - player.getZ());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player && !level().isClientSide()) {
            boolean shot = source.getDirectEntity() != player;
            if (!faces(player) || shot && !stance().open()) {
                playSound(SoundEvents.SHIELD_BLOCK, 1, 1.4f);
                if (faces(player) && !fighting) {
                    challenge(player);
                }
                return false;
            }
            if (!fighting) {
                challenge(player);
            }
            if (!stance().open()) {
                playSound(SoundEvents.SHIELD_BLOCK, 0.6f, 1.4f);
                return super.hurt(source, amount * (float) GUARD);
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        var dropped = spawnAtLocation(Things.LONGSWORD.get());
        if (dropped != null) {
            dropped.setUnlimitedLifetime();
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("home", NbtUtils.writeBlockPos(home));
        tag.putInt("facing", facing.get2DDataValue());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = NbtUtils.readBlockPos(tag, "home").orElse(blockPosition());
        facing = Direction.from2DDataValue(tag.getInt("facing"));
    }
}
